#pragma once

#include <concepts>


namespace logistics
{
    template <typename T>
    concept Numeric = std::integral<T> || std::floating_point<T>;
}
