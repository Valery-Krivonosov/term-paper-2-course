#pragma once

#include "money.hpp"
#include "trip.hpp"

#include <array>
#include <numeric>
#include <span>

namespace logistics
{
    inline constexpr std::size_t kUrgencyCount = 2;

    inline const std::array<Money, kUrgencyCount> DAILY_RATE{
        Money{ 100 },
        Money{ 250 },
    };

    [[nodiscard]] inline Money DailyRate(bool urgent)
    {
        return DAILY_RATE[urgent ? std::size_t{ 1 } : std::size_t{ 0 }];
    }

    [[nodiscard]] inline Money TripCost(const Trip& trip, int days)
    {
        return DailyRate(trip.urgent) * days;
    }

    [[nodiscard]] inline Money Total(std::span<const Money> amounts)
    {
        return std::accumulate(amounts.begin(), amounts.end(), Money{});
    }
}
