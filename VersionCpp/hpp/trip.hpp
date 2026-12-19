#pragma once

#include "money.hpp"

#include <ostream>
#include <string>
#include <cstdint>

namespace logistics {
    struct Trip {
        std::uint64_t orderId{ 0 };
        std::string plateNumber;
        std::string destination;
        double weightKg{ 0.0 };
        bool urgent{ false };
        bool completed{ false };
        Money cost{}; 

        [[nodiscard]] bool operator==(const Trip&) const = default;
    };

    inline std::ostream& operator<<(std::ostream& out, const Trip& trip)
    {
        return out <<"рейс заказа #" << trip.orderId
                    << " [" << trip.plateNumber << "] " << trip.destination
                    << ", " << trip.weightKg << " кг"
                    << (trip.urgent ? ", срочный" : ", обычный")
                    << (trip.completed ? ", доставлен" : ", в работе")
                    << ", " << trip.cost;
    }
}