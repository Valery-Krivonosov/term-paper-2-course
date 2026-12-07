#include "hpp/truck.hpp"
#include "hpp/van.hpp"
#include "hpp/cargopolicy.hpp"
#include "hpp/exceptions.hpp"
#include "hpp/money.hpp"
#include "hpp/algorithms.hpp"
#include "hpp/fleet.hpp"

#include <iostream>
#include <memory>
#include <vector>

using namespace logistics;

int main()
{
    std::cout << "\n============================= 1. Перегрузка функций Find =============================\n";
    std::vector<std::unique_ptr<BaseVehicle>> fleet;
    fleet.push_back(std::make_unique<Truck>("B456CD", 8.0, 3, 2021, std::make_unique<StandardCargoPolicy>()));
    fleet.push_back(std::make_unique<Van>("D222BB", 3.0, 2023, 12.0));
    fleet.push_back(std::make_unique<Truck>("E333EE", 5.0, 4, 2020, std::make_unique<StandardCargoPolicy>()));

    if (const auto* found = Find(fleet, "B456CD"))
    {
        std::cout << "по номеру: " << found->GetType() << " id=" << found->GetId() << "\n";
    }
    if (const auto* found = Find(fleet, 1001))
    {
        std::cout << "по id: " << found->GetType() << " " << found->GetPlateNumber() << "\n";
    }


    std::cout << "\n============================= 2. Перегрузка конструктора Truck =============================\n";
    Truck withPolicy{ "F111FF", 7.0, 3, 2021, std::make_unique<UrgentCargoPolicy>() };
    Truck withoutPolicy{ "G222GG", 7.0, 3, 2021 };
    std::cout << "с urgent объектом поведения: " << withPolicy.Describe() << "\n";
    std::cout << "со standard объектом поведения: " << withoutPolicy.Describe() << "\n";


    std::cout << "\n============================= 3. операторы Money =============================\n";
    const Money fine{ 10 };
    const Money deposit{ 250, 50 };
    Money total = fine * 12 + deposit;
    total += Money{ 0, 99 };
    std::cout << "штраф за 12 дней + залог: " << total << "\n";
    std::cout << "fine < deposit: " << (fine < deposit) << "\n";
    std::cout << "fine == Money{10,0}: " << (fine == Money{ 10, 0 }) << "\n";
    std::cout << "12 * fine: " << (12 * fine) << "\n";


    std::cout << "\n============================= 4. operator== для BaseVehicle =============================\n";
    Truck a{ "H333HH", 8.0, 3, 2021 };
    Truck b{ "H333HH", 6.0, 4, 2022 };
    Truck c{ "I444II", 8.0, 3, 2021 };
    std::cout << "a == b: " << (a == b) << "\n";
    std::cout << "a == c: " << (a == c) << "\n";


    std::cout << "\n============================= 5. operator<< для иерархии =============================\n";
    for (const auto& v : fleet)
    {
        std::cout << *v << "\n";
    }


    std::cout << "\n============================= 6. шаблон + концепт =============================\n";
    std::cout << "3 из 12: " << Percent(3, 12) << "%\n";
    std::cout << "1.5 из 6.0: " << Percent(1.5, 6.0) << "%\n";


    std::cout << "\n============================= 7. шаблонный класс =============================\n";
    Fleet<Truck> trucks{ "Грузовики" };
    trucks.Add(std::make_unique<Truck>("J555JJ", 8.0, 3, 2021, std::make_unique<StandardCargoPolicy>()));
    trucks.Add(std::make_unique<Truck>("K666KK", 6.0, 4, 2022, std::make_unique<StandardCargoPolicy>()));

    std::cout << trucks.GetName() << ": " << trucks.CountAvailable()
                                            << " из " << trucks.Size() << " свободны\n";

    std::cout << "первый: " << trucks[0].Describe() << "\n";

    Fleet<IAssignable> forLending{ "Выдача на рейс" };
    forLending.Add(std::make_unique<Truck>("L777LL", 7.0, 3, 2020, std::make_unique<StandardCargoPolicy>()));
    forLending.TakeAll(trucks);
    
    std::cout << forLending.GetName() << ": " << forLending.Size()
                                            << ", грузовиков осталось: " << trucks.Size() << "\n";

    return 0;
}
