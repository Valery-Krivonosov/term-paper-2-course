package logistics.trip;

import logistics.money.Money;


public record Trip(
        long orderId,
        String plateNumber,
        String destination,
        double weightKg,
        boolean urgent,
        boolean completed,
        Money cost) {

    public Trip completedCopy() {
        return new Trip(orderId, plateNumber, destination, weightKg, urgent, true, cost);
    }

    @Override
    public String toString() {
        return "рейс заказа #" + orderId
                + " [" + plateNumber + "] " + destination
                + ", " + weightKg + " кг"
                + (urgent ? ", срочный" : ", обычный")
                + (completed ? ", доставлен" : ", в работе")
                + ", " + cost;
    }
}
