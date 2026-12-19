#include "../hpp/dispatch.hpp"

#include "../hpp/exceptions.hpp"
#include "../hpp/iassignable.hpp"

#include <algorithm>
#include <iterator>
#include <ranges>
#include <string>
#include <utility>

namespace logistics
{
    Dispatcher::Dispatcher()
        : m_pickStrategy{ [](const VehicleList& fleet, const Cargo& cargo)
            {
                return FirstSuitable(fleet, cargo);
            }}
    {
    }

    void Dispatcher::Enqueue(Trip trip)
    {
        if (!trip.urgent)
        {
            m_queue.push_back(std::move(trip));
            return;
        }

        const auto position = std::ranges::find_if(m_queue, [](const Trip& queued) {
            return !queued.urgent;
        });
        m_queue.insert(position, std::move(trip));
    }

    void Dispatcher::Complete(std::uint64_t orderId)
    {
        const auto position = std::ranges::find_if(m_queue, [orderId](const Trip& trip) {
            return trip.orderId == orderId;
        });
        if (position == m_queue.end())
        {
            throw InvalidOrderState{ "рейс заказа id=" + std::to_string(orderId) + " не найден в очереди" };
        }

        position->completed = true;
        m_archive.push_back(std::move(*position));
        m_queue.erase(position);
    }

    bool Dispatcher::RemoveQueued(const Trip& trip)
    {
        return std::erase(m_queue, trip) > 0;
    }

    std::size_t Dispatcher::CancelDestination(const std::string& destination)
    {
        return std::erase_if(m_queue, [&destination](const Trip& trip) {
            return trip.destination == destination;
        });
    }

    bool Dispatcher::IsQueued(const Trip& trip) const
    {
        return std::ranges::find(m_queue, trip) != m_queue.end();
    }

    void Dispatcher::SortQueueByWeightDescending()
    {
        m_queue.sort([](const Trip& left, const Trip& right) {
            return left.weightKg > right.weightKg;
        });
    }

    void Dispatcher::SetSurcharge(const std::string& destination, Money surcharge)
    {
        m_surchargeByDestination[destination] = surcharge;
    }

    Money Dispatcher::SurchargeFor(const std::string& destination) const
    {
        const auto position = m_surchargeByDestination.find(destination);
        return position == m_surchargeByDestination.end() ? Money{} : position->second;
    }

    bool Dispatcher::HasSurcharge(const std::string& destination) const
    {
        return m_surchargeByDestination.contains(destination);
    }

    const std::map<std::string, Money>& Dispatcher::Surcharges() const
    {
        return m_surchargeByDestination;
    }

    std::size_t Dispatcher::PruneSmallSurcharges(Money minimum)
    {
        return std::erase_if(m_surchargeByDestination, [minimum](const auto& entry) {
            return entry.second < minimum;
        });
    }

    std::optional<Trip> Dispatcher::HeaviestArchived() const
    {
        const auto it = std::ranges::max_element(m_archive, {}, &Trip::weightKg);
        return it == m_archive.end() ? std::nullopt : std::optional<Trip>{ *it };
    }

    std::optional<Trip> Dispatcher::CheapestQueued() const
    {
        const auto it = std::ranges::min_element(m_queue, [](const Trip& left, const Trip& right) {
            return left.cost < right.cost;
        });
        return it == m_queue.end() ? std::nullopt : std::optional<Trip>{ *it };
    }

    bool Dispatcher::HasUrgentQueued() const
    {
        return std::ranges::any_of(m_queue, [](const Trip& trip) { return trip.urgent; });
    }

    bool Dispatcher::AllQueuedUrgent() const
    {
        return std::ranges::all_of(m_queue, [](const Trip& trip) { return trip.urgent; });
    }

    std::size_t Dispatcher::CountHeavyQueued() const
    {
        return static_cast<std::size_t>(std::ranges::count_if(m_queue, [this](const Trip& trip) {
            return trip.weightKg >= m_heavyThresholdKg;
        }));
    }

    void Dispatcher::SetHeavyThreshold(double weightKg)
    {
        m_heavyThresholdKg = weightKg;
    }

    std::pair<std::size_t, std::size_t> Dispatcher::CompareCaptures(double thresholdKg) const
    {
        const auto byValue = [thresholdKg](const Trip& trip) {
            return trip.weightKg > thresholdKg;
        };
        const auto byReference = [&thresholdKg](const Trip& trip) {
            return trip.weightKg > thresholdKg;
        };

        thresholdKg = thresholdKg / 2.0;

        return {
            static_cast<std::size_t>(std::ranges::count_if(m_queue, byValue)),
            static_cast<std::size_t>(std::ranges::count_if(m_queue, byReference)),
        };
    }

    std::vector<Trip> Dispatcher::AllTrips() const
    {
        std::vector<Trip> all;
        all.reserve(m_queue.size() + m_archive.size());
        std::ranges::copy(m_queue, std::back_inserter(all));
        std::ranges::copy(m_archive, std::back_inserter(all));
        return all;
    }

    std::vector<Trip> Dispatcher::UrgentArchived() const
    {
        std::vector<Trip> urgent;
        std::ranges::copy_if(m_archive, std::back_inserter(urgent), [](const Trip& trip) {
            return trip.urgent;
        });
        return urgent;
    }

    std::vector<Money> Dispatcher::ArchivedCosts() const
    {
        std::vector<Money> costs;
        costs.reserve(m_archive.size());
        std::ranges::transform(m_archive, std::back_inserter(costs), [](const Trip& trip) {
            return trip.cost;
        });
        return costs;
    }

    Money Dispatcher::ArchivedTotal() const
    {
        const std::vector<Money> costs = ArchivedCosts();
        return Total(costs);
    }

    std::vector<std::string> Dispatcher::UrgentDestinations() const
    {
        auto destinations = m_queue
            | std::views::filter([](const Trip& trip) { return trip.urgent; })
            | std::views::transform([](const Trip& trip) { return trip.destination; });

        std::vector<std::string> result;
        std::ranges::copy(destinations, std::back_inserter(result));
        return result;
    }

    std::size_t Dispatcher::EraseFreeFromArchive()
    {
        auto tail = std::ranges::remove_if(m_archive, [](const Trip& trip) {
            return trip.cost.GetKopecks() == 0;
        });
        const auto count = static_cast<std::size_t>(tail.size());
        m_archive.erase(tail.begin(), tail.end());
        return count;
    }

    void Dispatcher::SortArchiveByCost()
    {
        std::ranges::sort(m_archive, {}, &Trip::cost);
    }

    void Dispatcher::SortFleetByCapacity(VehicleList& fleet)
    {
        std::ranges::sort(fleet, [](const auto& left, const auto& right) {
            return left->GetCapacity() < right->GetCapacity();
        });
    }

    bool Dispatcher::CanTakeCargo(const BaseVehicle* vehicle, const Cargo& cargo)
    {
        const auto* assignable = dynamic_cast<const IAssignable*>(vehicle);
        return assignable != nullptr && assignable->IsAvailable() && assignable->CanTake(cargo);
    }

    const BaseVehicle* Dispatcher::FirstSuitable(const VehicleList& fleet, const Cargo& cargo)
    {
        const auto it = std::ranges::find_if(fleet, [&cargo](const auto& vehicle) {
            return CanTakeCargo(vehicle.get(), cargo);
        });
        return it == fleet.end() ? nullptr : it->get();
    }

    bool Dispatcher::HasSuitableVehicle(const VehicleList& fleet, const Cargo& cargo)
    {
        return std::ranges::any_of(fleet, [&cargo](const auto& vehicle) {
            return CanTakeCargo(vehicle.get(), cargo);
        });
    }

    std::vector<const BaseVehicle*> Dispatcher::AvailableVehicles(const VehicleList& fleet)
    {
        std::vector<const BaseVehicle*> available;
        available.reserve(fleet.size());
        std::ranges::transform(
            fleet | std::views::filter([](const auto& vehicle) {
                return vehicle->GetState() == BaseVehicle::State::eAvailable;
            }),
            std::back_inserter(available),
            [](const auto& vehicle) { return vehicle.get(); });
        return available;
    }

    const BaseVehicle* Dispatcher::PickVehicle(const VehicleList& fleet, const Cargo& cargo) const
    {
        return m_pickStrategy ? m_pickStrategy(fleet, cargo) : nullptr;
    }

    void Dispatcher::SetPickStrategy(PickStrategy strategy)
    {
        m_pickStrategy = std::move(strategy);
    }
}
