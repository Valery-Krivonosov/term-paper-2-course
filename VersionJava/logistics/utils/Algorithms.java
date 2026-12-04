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
        for (BaseVehicle v : fleet) {
            if (v.getPlateNumber().equals(plateNumber)) {
                return v;
            }
        }
        return null;
    }

    public static BaseVehicle find(List<? extends BaseVehicle> fleet, int id) {
        for (BaseVehicle v : fleet) {
            if (v.getId() == id) {
                return v;
            }
        }
        return null;
    }
}