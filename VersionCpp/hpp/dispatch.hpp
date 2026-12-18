#pragma once

#include "algorithms.hpp"
#include "basevehicle.hpp"
#include "cargo.hpp"
#include "tariffs.hpp"
#include "trip.hpp"

#include <cstdint>
#include <functional>
#include <list>
#include <map>
#include <optional>
#include <string>
#include <utility>
#include <vector>

namespace logistics
{

    class Dispatcher
    {
    public:
        using PickStrategy = std::function<const BaseVehicle*(const VehicleList&, const Cargo&)>;

        Dispatcher();

        void Enqueue(Trip trip);
        void Complete(std::uint64_t orderId);
        bool RemoveQueued(const Trip& trip);
        std::size_t CancelDestination(const std::string& destination);
        [[nodiscard]] bool IsQueued(const Trip& trip) const;
        void SortQueueByWeightDescending();

        void SetSurcharge(const std::string& destination, Money surcharge);
        [[nodiscard]] Money SurchargeFor(const std::string& destination) const;
        [[nodiscard]] bool HasSurcharge(const std::string& destination) const;
        [[nodiscard]] const std::map<std::string, Money>& Surcharges() const;
        std::size_t PruneSmallSurcharges(Money minimum);

        [[nodiscard]] std::optional<Trip> HeaviestArchived() const;
        [[nodiscard]] std::optional<Trip> CheapestQueued() const;
        [[nodiscard]] bool HasUrgentQueued() const;
        [[nodiscard]] bool AllQueuedUrgent() const;
        [[nodiscard]] std::size_t CountHeavyQueued() const;

        void SetHeavyThreshold(double weightKg);
        [[nodiscard]] std::pair<std::size_t, std::size_t> CompareCaptures(double thresholdKg) const;
        [[nodiscard]] std::vector<Trip> AllTrips() const;
        [[nodiscard]] std::vector<Trip> UrgentArchived() const;
        [[nodiscard]] std::vector<Money> ArchivedCosts() const;
        [[nodiscard]] Money ArchivedTotal() const;
        [[nodiscard]] std::vector<std::string> UrgentDestinations() const;
        std::size_t EraseFreeFromArchive();
        void SortArchiveByCost();

        static void SortFleetByCapacity(VehicleList& fleet);
        [[nodiscard]] static bool CanTakeCargo(const BaseVehicle* vehicle, const Cargo& cargo);
        [[nodiscard]] static const BaseVehicle* FirstSuitable(const VehicleList& fleet, const Cargo& cargo);
        [[nodiscard]] static bool HasSuitableVehicle(const VehicleList& fleet, const Cargo& cargo);
        [[nodiscard]] static std::vector<const BaseVehicle*> AvailableVehicles(const VehicleList& fleet);

        [[nodiscard]] const BaseVehicle* PickVehicle(const VehicleList& fleet, const Cargo& cargo) const;
        void SetPickStrategy(PickStrategy strategy);

        [[nodiscard]] std::size_t QueueSize() const { return m_queue.size(); }
        [[nodiscard]] std::size_t ArchiveSize() const { return m_archive.size(); }
        [[nodiscard]] const std::list<Trip>& Queue() const { return m_queue; }
        [[nodiscard]] const std::vector<Trip>& Archive() const { return m_archive; }

    private:
        std::list<Trip>              m_queue{};
        std::vector<Trip>            m_archive{};
        std::map<std::string, Money> m_surchargeByDestination{};
        PickStrategy                 m_pickStrategy{};
        double                       m_heavyThresholdKg{ 5000.0 };
    };
}