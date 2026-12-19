package logistics.utils;


import logistics.vehicle.BaseVehicle;
import java.util.List;

public final class Algorithms {
    private Algorithms() {
    }

    public static <T extends Number> double percent(T part, T whole) {
        if (whole.doubleValue() == 0) {
            throw new IllegalArgumentException("percent: whole == 0");
        }
        return 100.0 * part.doubleValue() / whole.doubleValue();
    }

    public static BaseVehicle find(List<? extends BaseVehicle> fleet, String plateNumber) {
        return fleet.stream()
                .filter(vehicle -> vehicle.getPlateNumber().equals(plateNumber))
                .findFirst()
                .orElse(null);
    }

    public static BaseVehicle find(List<? extends BaseVehicle> fleet, int id) {
        return fleet.stream()
                .filter(vehicle -> vehicle.getId() == id)
                .findFirst()
                .orElse(null);
    }

    public static <T> void printAll(Iterable<? extends T> container) {
        container.forEach(element -> System.out.println("  " + element));
    }
}