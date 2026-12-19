#pragma once

#include "iassignable.hpp"

#include <algorithm>
#include <iterator>
#include <concepts>
#include <memory>
#include <string>
#include <string_view>
#include <utility>
#include <vector>

namespace logistics
{
    template <typename T>
    requires std::derived_from<T, IAssignable>
    class Fleet
    {
    private:
        std::string m_name{};
        std::vector<std::unique_ptr<T>> m_items{};

    public:
        explicit Fleet(std::string_view name)
            : m_name{ name }
        {}

        void Add(std::unique_ptr<T> item)
        {
            m_items.push_back(std::move(item));
        }

        [[nodiscard]] std::size_t Size() const
        {
            return m_items.size();
        }

        [[nodiscard]] std::size_t CountAvailable() const
        {
            return std::dynamic_cast<std::size_t>(std::ranges::count_if(
                m_items, [](const auto& item) {return item->IsAvailable();}
            ));
        }

        T& operator[](std::size_t index)
        {
            return *m_items.at(index);
        }

        const T& operator[](std::size_t index) const
        {
            return *m_items.at(index);
        }

        std::vector<std::unique_ptr<T>> ReleaseAll()
        {
            return std::exchange(m_items, {});
        }

        template <typename U>
        requires std::derived_from<U, T>
        void TakeAll(Fleet<U>& other)
        {
            auto released = other.ReleaseAll();
            std::ranges::move(released, std::back_inserter(m_items));
        }

        [[nodiscard]] const std::string& GetName() const
        {
            return m_name;
        }
    };
}