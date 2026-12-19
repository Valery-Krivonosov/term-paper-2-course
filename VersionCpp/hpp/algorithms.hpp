#pragma once

#include "concepts.hpp"
#include "basevehicle.hpp"

#include <memory>
#include <stdexcept>
#include <string_view>
#include <vector>

namespace logistics
{
    template <Numeric T>
    [[nodiscard]] double Percent(T part, T whole)
    {
        if (whole == 0)
        {
            throw std::invalid_argument{ "Percent: whole == 0" };
        }
        return 100.0 * static_cast<double>(part) / static_cast<double>(whole);
    }

    using VehicleList = std::vector<std::unique_ptr<BaseVehicle>>;

    [[nodiscard]] inline const BaseVehicle* Find(const VehicleList& fleet, std::string_view plateNumber)
    {
        const auto rez = std::ranges::find_if(fleet, [plateNumber](const auto& vehicle) {
            return vehicle->GetPlateNumber() == plateNumber;
        });
        return rez == fleet.end() ? nullptr : rez->get();
    }

    [[nodiscard]] inline const BaseVehicle* Find(const VehicleList& fleet, std::uint64_t id)
    {
        const auto rez = std::ranges::find_if(fleet, [id](const auto& vehicle) {
            return vehicle->GetId() == id;
        });
        return rez == fleet.end() ? nullptr : rez->get();
    }
}
