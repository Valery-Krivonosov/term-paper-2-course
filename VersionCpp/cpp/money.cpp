#include "../hpp/money.hpp"

#include <iomanip>
#include <ostream>

namespace logistics
{
    std::ostream& operator<<(std::ostream& out, Money money)
    {
        return out << money.m_kopecks / 100 << ","
                   << std::setw(2) 
                   << std::setfill('0') 
                   << money.m_kopecks % 100
                   << std::setfill(' ') << " руб.";
    }
}
