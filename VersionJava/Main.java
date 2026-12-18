import logistics.cargo.Cargo;
import logistics.dispatch.Dispatcher;
import logistics.money.Money;
import logistics.payment.Payment;
import logistics.policy.StandardCargoPolicy;
import logistics.tariffs.Tariffs;
import logistics.trip.Trip;
import logistics.utils.Algorithms;
import logistics.vehicle.BaseVehicle;
import logistics.vehicle.Truck;
import logistics.vehicle.Van;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class Main {
    private static Trip makeTrip(long orderId, String plateNumber, String destination,
            double weightKg, boolean urgent, int days) {
        Trip draft = new Trip(orderId, plateNumber, destination, weightKg, urgent, false, new Money(0));
        return new Trip(orderId, plateNumber, destination, weightKg, urgent, false,
                Tariffs.tripCost(draft, days));
    }

    public static void main(String[] args) {
        System.out.println("=============== 1. Контейнеры ===============");
        List<BaseVehicle> fleet = new ArrayList<>();
        fleet.add(new Truck("B456CD", 8.0, 3, 2021, new StandardCargoPolicy()));
        fleet.add(new Van("D222BB", 3.0, 2023, 12.0));
        fleet.add(new Truck("G222GG", 12.0, 5, 2022, new StandardCargoPolicy()));
        fleet.forEach(vehicle -> System.out.println("  " + vehicle.describe()));

        BaseVehicle byPlate = Algorithms.find(fleet, "B456CD");
        if (byPlate != null) {
            System.out.println("find_if(номер): " + byPlate.getType() + " id=" + byPlate.getId());
        }
        BaseVehicle byId = Algorithms.find(fleet, fleet.get(1).getId());
        if (byId != null) {
            System.out.println("find_if(id): " + byId.getPlateNumber());
        }

        Dispatcher.sortFleetByCapacity(fleet);

        Cargo lightCargo = new Cargo(2500.0, "Казань");
        Cargo heavyCargo = new Cargo(9000.0, "Сочи");
        System.out.println("anyMatch: 2500 кг -> " + Dispatcher.hasSuitableVehicle(fleet, lightCargo)
                + ", 9000 кг -> " + Dispatcher.hasSuitableVehicle(fleet, heavyCargo));
        System.out.println("stream::filter, свободных машин: "
                + Dispatcher.availableVehicles(fleet).size());

        Dispatcher dispatcher = new Dispatcher();
        BaseVehicle first = dispatcher.pickVehicle(fleet, lightCargo);
        if (first != null) {
            System.out.println("функциональное поле по умолчанию: " + first.getPlateNumber()
                    + " (" + first.getType() + ")");
        }

        dispatcher.setPickStrategy((vehicles, cargo) -> vehicles.stream()
                .filter(vehicle -> Dispatcher.canTakeCargo(vehicle, cargo))
                .max(Comparator.comparingDouble(BaseVehicle::getCapacity))
                .orElse(null));
        BaseVehicle best = dispatcher.pickVehicle(fleet, lightCargo);
        if (best != null) {
            System.out.println("функциональное поле после замены: " + best.getPlateNumber()
                    + " (" + best.getType() + ")");
        }


        System.out.println("\n=============== 2. LinkedList очередь рейсов ===============");
        Trip trip1 = makeTrip(1, "B456CD", "Москва", 3200.0, false, 2);
        Trip trip2 = makeTrip(2, "D222BB", "Казань", 1500.0, false, 1);
        Trip trip3 = makeTrip(3, "G222GG", "Сочи", 9000.0, true, 1);

        dispatcher.enqueue(trip1);
        dispatcher.enqueue(trip2);
        dispatcher.enqueue(trip3);
        dispatcher.enqueue(makeTrip(4, "E333EE", "Самара", 900.0, false, 1));

        System.out.println("очередь (" + dispatcher.queueSize() + "), срочные впереди:");
        for (Trip trip : dispatcher.queue()) {
            System.out.println("  #" + trip.orderId() + " " + trip.destination() + " "
                    + trip.weightKg() + " кг" + (trip.urgent() ? " срочный" : ""));
        }

        dispatcher.sortQueueByWeightDescending();   
        System.out.print("list.sort по весу:");
        for (Trip trip : dispatcher.queue()) {
            System.out.print(" #" + trip.orderId());
        }
        System.out.println();

        System.out.println("remove(trip2): " + dispatcher.removeQueued(trip2)
                + ", contains(trip1): " + dispatcher.isQueued(trip1));
        System.out.println("removeIf(Самара): " + dispatcher.cancelDestination("Самара"));


        System.out.println("\n=============== 3. словарь: надбавки по направлениям ===============");
        dispatcher.setSurcharge("Москва", Money.of(700));
        dispatcher.setSurcharge("Казань", Money.of(250));
        dispatcher.setSurcharge("Сочи", Money.of(900));
        dispatcher.setSurcharge("Тверь", Money.of(60));
        for (var entry : dispatcher.surcharges().entrySet()) {
            System.out.println("  " + entry.getKey() + " -> " + entry.getValue());
        }
        System.out.println("removeIf(< 100 руб.): " + dispatcher.pruneSmallSurcharges(Money.of(100))
                + ", осталось " + dispatcher.surcharges().size());


        System.out.println("\n=============== 4. Массив и subList ===============");
        Money[] fees = { Money.of(120), Money.of(250), Money.of(80) };
        List<Money> feeList = List.of(Money.of(120), Money.of(250), Money.of(80));
        System.out.println("DailyRate: " + Tariffs.dailyRate(false) + " / " + Tariffs.dailyRate(true)
                + ", Total(DAILY_RATE) = " + Tariffs.total(Tariffs.DAILY_RATE));
        System.out.println("Total(array) = " + Tariffs.total(fees)
                + ", Total(list) = " + Tariffs.total(feeList)
                + ", Total(subList(0, 2)) = " + Tariffs.total(feeList.subList(0, 2)));


        System.out.println("\n=============== 5. Захваты лямбд ===============");
        dispatcher.setHeavyThreshold(3000.0);
        System.out.println("рейсов >= 3000 кг в очереди: " + dispatcher.countHeavyQueued());
        Dispatcher.CaptureCounts capture = dispatcher.compareCaptures(5000.0);
        System.out.println("порог 5000, затем 2500: по значению " + capture.byValue()
                + ", по ссылке " + capture.byReference());


        System.out.println("\n=============== 6. Обобщённая лямбда (метод printAll) ===============");
        System.out.println("list<Trip>:");
        Algorithms.printAll(dispatcher.queue());
        System.out.println("vector<Money>:");
        Algorithms.printAll(feeList);
        System.out.println("array<Money, 3>:");
        Algorithms.printAll(Arrays.asList(fees));


        System.out.println("\n=============== 7. Алгоритмы ===============");
        System.out.println("anyMatch(срочный в очереди): " + dispatcher.hasUrgentQueued()
                + ", allMatch(все срочные): " + dispatcher.allQueuedUrgent());
        System.out.print("filter|map по срочным:");
        for (String destination : dispatcher.urgentDestinations()) {
            System.out.print(" " + destination);
        }
        System.out.println();

        dispatcher.cheapestQueued().ifPresent(trip ->
                System.out.println("min_element очереди: #" + trip.orderId() + " " + trip.cost()));

        dispatcher.complete(1);
        dispatcher.complete(3);
        dispatcher.heaviestArchived().ifPresent(trip ->
                System.out.println("max_element архива: #" + trip.orderId() + " " + trip.weightKg() + " кг"));

        System.out.println("copy_if: срочных в архиве " + dispatcher.urgentArchived().size());

        dispatcher.enqueue(makeTrip(5, "A000AA", "Тула", 100.0, false, 0));
        dispatcher.complete(5);
        dispatcher.sortArchiveByCost();
        System.out.println("sort архива по стоимости:");
        for (Trip trip : dispatcher.archive()) {
            System.out.println("  #" + trip.orderId() + " " + trip.cost());
        }
        System.out.println("map + total: " + dispatcher.archivedTotal()
                + ", copy всех рейсов: " + dispatcher.allTrips().size());
        System.out.println("removeIf бесплатных: " + dispatcher.eraseFreeFromArchive()
                + ", в архиве " + dispatcher.archiveSize());


        System.out.println("\n=============== 8. Payment: sealed interface, records, pattern matching ===============");
        Payment[] payments = {
                new Payment.Cash(Money.of(1200)),
                new Payment.Card(Money.of(4000), "4421"),
                new Payment.Waiver("сотрудник"),
        };
        Money paid = new Money(0);
        for (Payment payment : payments) {
            System.out.println("  " + Payment.describe(payment));
            paid = paid.plus(Payment.received(payment));
        }
        System.out.println("поступило: " + paid);
    }
}