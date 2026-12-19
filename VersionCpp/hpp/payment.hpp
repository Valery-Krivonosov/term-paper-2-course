#pragma once

#include "money.hpp"

#include <ostream>
#include <string>
#include <variant>

namespace logistics
{
    struct Cash
    {
        Money amount{};
    };

    struct Card
    {
        Money amount{};
        std::string lastDigits{};
    };

    struct Waiver
    {
        std::string reason{};
    };

    using Payment = std::variant<Cash, Card, Waiver>;

    template <typename... Handlers>
    struct Overloaded : Handlers...
    {
        using Handlers::operator()...;
    };

    template <typename... Handlers>
    Overloaded(Handlers...) -> Overloaded<Handlers...>;

    inline std::ostream& operator<<(std::ostream& out, const Payment& payment)
    {
        std::visit(Overloaded{
            [&out](const Cash& cash) { out << "наличными " << cash.amount; },
            [&out](const Card& card) { out << "картой *" << card.lastDigits << " " << card.amount; },
            [&out](const Waiver& waiver) { out << "списан: " << waiver.reason; },
        }, payment);
        return out;
    }

    [[nodiscard]] inline Money Received(const Payment& payment)
    {
        return std::visit([](const auto& concrete) -> Money {
            if constexpr (requires { concrete.amount; })
            {
                return concrete.amount;
            }
            else
            {
                return Money{};
            }
        }, payment);
    }
}
