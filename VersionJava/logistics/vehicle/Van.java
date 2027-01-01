package logistics.vehicle;

import logistics.Assignable;
import logistics.cargo.Cargo;
import logistics.exception.NoAvailableVehicleException;


public final class Van extends BaseVehicle implements Assignable {
    private double volume;

    public Van(String plateNumber, double capacity, int year, double volume) {
        super(plateNumber, capacity, year);
        this.volume = volume;
    }

    public Van(Van other) {
        super(other);
        this.volume = other.volume;
    }

    @Override
    public String getType() {
        return "Фургон";
    }

    @Override
    public String describe() {
        String stateStr = switch (getState()) {
            case AVAILABLE -> "Свободен";
            case ON_TRIP -> "В рейсе";
            case IN_REPAIR -> "На техосмотре";
        };
        return "ID: " + getId() + ", Фургон, Госномер: " + getPlateNumber() +
               ", Тоннаж: " + getCapacity() + "т, " +
               "Год: " + year + ", " +
               "Объем: " + volume + " кубических метров, " +
               "Состояние: " + stateStr;
    }

    @Override
    public BaseVehicle cloneVehicle() {
        return new Van(this);
    }

    @Override 
    public String getKind() {
        return "фургон";
    }

    @Override
    public boolean canCarry(Cargo cargo) {
        return cargo.getWeightKg() <= getCapacity() * 1000.0;
    }

    @Override
    public boolean canTake(Cargo cargo) {
        return getState() == State.AVAILABLE && canCarry(cargo);
    }

    @Override
    public void assignTo(long orderId) {
        if (getState() != State.AVAILABLE) {
            throw new NoAvailableVehicleException("фургон " + getPlateNumber() + " занят");
        }
        
        setState(State.ON_TRIP);
        System.out.println("[Van] " + getPlateNumber() + " назначен на заказ id=" + orderId);
    }

    @Override 
    public void completeTrip() { 
        setState(State.AVAILABLE); 
    }
    
    @Override 
    public boolean isAvailable() { 
        return getState() == State.AVAILABLE; 
    }
}
