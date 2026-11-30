#pragma once

#include <compare>
#include <iosfwd>

namespace logistics
{
    class Money
    {
    private:
        long long m_kopecks{ 0 };

    public:
        Money() = default;
        
        explicit Money(long long rubles, int kopecks = 0)
            : m_kopecks{ rubles * 100 + kopecks }
        {}

        [[nodiscard]] long long GetKopecks() const { return m_kopecks; }

        Money& operator+=(Money other)
        {
            m_kopecks += other.m_kopecks;
            return *this;
        }

        friend Money operator+(Money left, Money right)
        {
            left += right;
            return left;
        }

        friend Money operator*(Money price, int count)
        {
            price.m_kopecks *= count;
            return price;
        }

        friend Money operator*(int count, Money price)
        {
            return price * count;
        }

        auto operator<=>(const Money&) const = default;

        friend std::ostream& operator<<(std::ostream& out, Money money);
    };
}
