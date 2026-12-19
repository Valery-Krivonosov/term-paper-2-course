#include "hpp/algorithms.hpp"
#include "hpp/cargopolicy.hpp"
#include "hpp/dispatch.hpp"
#include "hpp/money.hpp"
#include "hpp/payment.hpp"
#include "hpp/tariffs.hpp"
#include "hpp/trip.hpp"
#include "hpp/truck.hpp"
#include "hpp/van.hpp"

#include <algorithm>
#include <array>
#include <cstdint>
#include <iostream>
#include <memory>
#include <ranges>
#include <span>
#include <string>
#include <utility>
#include <vector>

using namespace logistics;

Trip MakeTrip(std::uint64_t orderId, std::string plate, std::string destination,
    double weightKg, bool urgent, int days)
{
    Trip trip{ orderId, std::move(plate), std::move(destination), weightKg, urgent, false, Money{} };
    trip.cost = TripCost(trip, days);
    return trip;
}


int main()
{
    std::cout << "==================== 1. Контейнеры ====================\n";
    VehicleList fleet;
    fleet.push_back(std::make_unique<Truck>("B456CD", 8.0, 3, 2021, std::make_unique<StandardCargoPolicy>()));
    fleet.push_back(std::make_unique<Van>("D222BB", 3.0, 2023, 12.0));
    fleet.push_back(std::make_unique<Truck>("G222GG", 12.0, 5, 2022, std::make_unique<StandardCargoPolicy>()));
    std::ranges::for_each(fleet, [](const auto& vehicle) { std::cout << "  " << *vehicle << "\n"; });

    if (const auto* byPlate = Find(fleet, "B456CD"))
    {
        std::cout << "find_if(номер): " << byPlate->GetType() << " id=" << byPlate->GetId() << "\n";
    }
    if (const auto* byId = Find(fleet, fleet[1]->GetId()))
    {
        std::cout << "find_if(id): " << byId->GetPlateNumber() << "\n";
    }

    Dispatcher::SortFleetByCapacity(fleet);

    const Cargo lightCargo{ 2500.0, "Казань" };
    const Cargo heavyCargo{ 9000.0, "Сочи" };
    std::cout << "any_of: 2500 кг -> " << std::boolalpha
              << Dispatcher::HasSuitableVehicle(fleet, lightCargo)
              << ", 9000 кг -> " << Dispatcher::HasSuitableVehicle(fleet, heavyCargo) << "\n";

    const std::vector<const BaseVehicle*> available = Dispatcher::AvailableVehicles(fleet);
    std::cout << "views::filter|transform, свободных машин: " << available.size() << "\n";

    Dispatcher dispatcher;
    if (const auto* first = dispatcher.PickVehicle(fleet, lightCargo))
    {
        std::cout << "std::function по умолчанию: " << first->GetPlateNumber() << " (" << first->GetType() << ")\n";
    }


    dispatcher.SetPickStrategy([](const VehicleList& vehicles, const Cargo& cargo) -> const BaseVehicle*
    {
        auto suitable = vehicles
            | std::views::filter([&cargo](const auto& vehicle) {
                return Dispatcher::CanTakeCargo(vehicle.get(), cargo);
            })
            | std::views::transform([](const auto& vehicle) { return vehicle.get(); });
        const auto best = std::ranges::max_element(suitable, {}, [](const BaseVehicle* vehicle) {
            return vehicle->GetCapacity();
        });
        return best == suitable.end() ? nullptr : *best;
    });
    if (const auto* best = dispatcher.PickVehicle(fleet, lightCargo))
    {
        std::cout << "std::function после замены: " << best->GetPlateNumber() << " (" << best->GetType() << ")\n";
    }


    std::cout << "\n====================== 2. std::list очередь рейсов ======================\n";
    const Trip trip1 = MakeTrip(1, "B456CD", "Москва", 3200.0, false, 2);
    const Trip trip2 = MakeTrip(2, "D222BB", "Казань", 1500.0, false, 1);
    const Trip trip3 = MakeTrip(3, "G222GG", "Сочи", 9000.0, true, 1);

    dispatcher.Enqueue(trip1);
    dispatcher.Enqueue(trip2);
    dispatcher.Enqueue(trip3);
    dispatcher.Enqueue(MakeTrip(4, "E333EE", "Самара", 900.0, false, 1));

    std::cout << "очередь (" << dispatcher.QueueSize() << "), срочные впереди:\n";
    for (const Trip& trip : dispatcher.Queue())
    {
        std::cout << "  #" << trip.orderId << " " << trip.destination << " " << trip.weightKg << " кг"
                  << (trip.urgent ? " срочный" : "") << "\n";
    }

    dispatcher.SortQueueByWeightDescending();
    std::cout << "list.sort по весу:";
    for (const Trip& trip : dispatcher.Queue())
    {
        std::cout << " #" << trip.orderId;
    }
    std::cout << "\n";

    std::cout << "std::erase(trip2): " << std::boolalpha << dispatcher.RemoveQueued(trip2)
              << ", std::find(trip1): " << dispatcher.IsQueued(trip1) << "\n";
    std::cout << "std::erase_if(Самара): " << dispatcher.CancelDestination("Самара") << "\n";


    std::cout << "\n====================== 3. std::map: надбавки по направлениям ======================\n";
    dispatcher.SetSurcharge("Москва", Money{ 700 });
    dispatcher.SetSurcharge("Казань", Money{ 250 });
    dispatcher.SetSurcharge("Сочи", Money{ 900 });
    dispatcher.SetSurcharge("Тверь", Money{ 60 });
    for (const auto& [destination, surcharge] : dispatcher.Surcharges())
    {
        std::cout << "  " << destination << " -> " << surcharge << "\n";
    }
    std::cout << "std::erase_if(< 100 руб.): " << dispatcher.PruneSmallSurcharges(Money{ 100 })
              << ", осталось " << dispatcher.Surcharges().size() << "\n";


    std::cout << "\n====================== 4. std::array и std::span ======================\n";
    const std::array<Money, 3> fees{ Money{ 120 }, Money{ 250 }, Money{ 80 } };
    const std::vector<Money> feeList{ Money{ 120 }, Money{ 250 }, Money{ 80 } };
    std::cout << "DailyRate: " << DailyRate(false) << " / " << DailyRate(true)
              << ", Total(DAILY_RATE) = " << Total(DAILY_RATE) << "\n";
    std::cout << "Total(array) = " << Total(fees) << ", Total(vector) = " << Total(feeList)
              << ", Total(span.first(2)) = " << Total(std::span{ feeList }.first(2)) << "\n";


    std::cout << "\n====================== 5. Захваты лямбд ======================\n";
    dispatcher.SetHeavyThreshold(3000.0);
    std::cout << "[this] рейсов >= 3000 кг в очереди: " << dispatcher.CountHeavyQueued() << "\n";
    const auto [byValue, byReference] = dispatcher.CompareCaptures(5000.0);
    std::cout << "порог 5000, затем 2500: по значению " << byValue
              << ", по ссылке " << byReference << "\n";


    std::cout << "\n====================== 6. Обобщённая лямбда ======================\n";
    auto printAll = [](const auto& container)
    {
        for (const auto& element : container)
        {
            std::cout << "  " << element << "\n";
        }
    };
    std::cout << "list<Trip>:\n";
    printAll(dispatcher.Queue());
    std::cout << "vector<Money>:\n";
    printAll(feeList);
    std::cout << "array<Money, 3>:\n";
    printAll(fees);


    std::cout << "\n====================== 7. Алгоритмы ======================\n";
    std::cout << "any_of(срочный в очереди): " << dispatcher.HasUrgentQueued()
              << ", all_of(все срочные): " << dispatcher.AllQueuedUrgent() << "\n";
    std::cout << "views::filter|transform по срочным:";
    for (const std::string& destination : dispatcher.UrgentDestinations())
    {
        std::cout << " " << destination;
    }
    std::cout << "\n";

    if (const auto cheapest = dispatcher.CheapestQueued())
    {
        std::cout << "min_element очереди: #" << cheapest->orderId << " " << cheapest->cost << "\n";
    }

    dispatcher.Complete(1);
    dispatcher.Complete(3);
    if (const auto heaviest = dispatcher.HeaviestArchived())
    {
        std::cout << "max_element архива: #" << heaviest->orderId << " " << heaviest->weightKg << " кг\n";
    }

    std::cout << "copy_if: срочных в архиве " << dispatcher.UrgentArchived().size() << "\n";

    dispatcher.Enqueue(MakeTrip(5, "A000AA", "Тула", 100.0, false, 0));   // стоимость 0
    dispatcher.Complete(5);
    dispatcher.SortArchiveByCost();   // std::ranges::sort
    std::cout << "std::sort архива по стоимости:\n";
    for (const Trip& trip : dispatcher.Archive())
    {
        std::cout << "  #" << trip.orderId << " " << trip.cost << "\n";
    }
    std::cout << "transform + span Total: " << dispatcher.ArchivedTotal()
              << ", copy всех рейсов: " << dispatcher.AllTrips().size() << "\n";
    std::cout << "remove_if + erase бесплатных: " << dispatcher.EraseFreeFromArchive()
              << ", в архиве " << dispatcher.ArchiveSize() << "\n";


    std::cout << "\n====================== 8. std::variant и std::visit ======================\n";
    const std::array<Payment, 3> payments{
        Cash{ Money{ 1200 } },
        Card{ Money{ 4000 }, "4421" },
        Waiver{ "сотрудник" },
    };
    Money paid{};
    for (const Payment& payment : payments)
    {
        std::cout << "  " << payment << "\n";
        paid += Received(payment);
    }
    std::cout << "поступило: " << paid << "\n";

    return 0;
}
