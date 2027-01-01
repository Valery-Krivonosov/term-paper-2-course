package logistics.dispatch;

import logistics.Assignable;
import logistics.cargo.Cargo;
import logistics.exception.InvalidOrderStateException;
import logistics.money.Money;
import logistics.tariffs.Tariffs;
import logistics.trip.Trip;
import logistics.vehicle.BaseVehicle;


import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;


public class Dispatcher {
    @FunctionalInterface
    public interface PickStrategy {
        BaseVehicle pick(List<BaseVehicle> fleet, Cargo cargo, boolean urgent);
    }

    public record CaptureCounts(long byValue, long byReference) {
    }

    private final LinkedList<Trip> queue = new LinkedList<>();
    private final List<Trip> archive = new ArrayList<>();
    private final TreeMap<String, Money> surchargeByDestination = new TreeMap<>();
    private PickStrategy pickStrategy;
    private double heavyThresholdKg = 5000.0;

    public Dispatcher() {
        this.pickStrategy = (fleet, cargo, urgent) -> firstSuitable(fleet, cargo);
    }

    public void enqueue(Trip trip) {
        if (!trip.urgent()) {
            queue.addLast(trip);
            return;
        }

        ListIterator<Trip> iterator = queue.listIterator();
        while (iterator.hasNext()) {
            if (!iterator.next().urgent()) {
                iterator.previous();
                iterator.add(trip);
                return;
            }
        }
        queue.addLast(trip);
    }

    public void complete(long orderId) {
        Trip found = queue.stream()
                .filter(trip -> trip.orderId() == orderId)
                .findFirst()
                .orElseThrow(() -> new InvalidOrderStateException(
                        "рейс заказа id=" + orderId + " не найден в очереди"));
        queue.remove(found);
        archive.add(found.completedCopy());
    }

    public boolean removeQueued(Trip trip) {
        return queue.remove(trip);
    }

    public boolean isQueued(Trip trip) {
        return queue.contains(trip);
    }

    public int cancelDestination(String destination) {
        int before = queue.size();
        queue.removeIf(trip -> trip.destination().equals(destination));
        return before - queue.size();
    }

    public void sortQueueByWeightDescending() {
        queue.sort(Comparator.comparingDouble(Trip::weightKg).reversed());
    }

    public void setSurcharge(String destination, Money surcharge) {
        surchargeByDestination.put(destination, surcharge);
    }

    public boolean removeSurcharge(String destination) {
        return surchargeByDestination.remove(destination) != null;
    }

    public Money surchargeFor(String destination) {
        return surchargeByDestination.getOrDefault(destination, new Money(0));
    }

    public boolean hasSurcharge(String destination) {
        return surchargeByDestination.containsKey(destination);
    }

    public Map<String, Money> surcharges() {
        return Collections.unmodifiableMap(surchargeByDestination);
    }

    public int pruneSmallSurcharges(Money minimum) {
        int before = surchargeByDestination.size();
        surchargeByDestination.entrySet().removeIf(entry -> entry.getValue().compareTo(minimum) < 0);
        return before - surchargeByDestination.size();
    }

    public Optional<Trip> heaviestArchived() {
        return archive.stream().max(Comparator.comparingDouble(Trip::weightKg));
    }

    public Optional<Trip> cheapestQueued() {
        return queue.stream().min(Comparator.comparing(Trip::cost));
    }

    public boolean hasUrgentQueued() {
        return queue.stream().anyMatch(Trip::urgent);
    }

    public boolean allQueuedUrgent() {
        return queue.stream().allMatch(Trip::urgent);
    }

    public long countHeavyQueued() {
        return queue.stream().filter(trip -> trip.weightKg() >= this.heavyThresholdKg).count();
    }

    public void setHeavyThreshold(double weightKg) {
        this.heavyThresholdKg = weightKg;
    }

    public CaptureCounts compareCaptures(double thresholdKg) {
        final double snapshot = thresholdKg;
        final double[] box = { thresholdKg };

        Predicate<Trip> byValue = trip -> trip.weightKg() > snapshot;
        Predicate<Trip> byReference = trip -> trip.weightKg() > box[0];

        box[0] = thresholdKg / 2.0;

        long byValueCount = queue.stream().filter(byValue).count();
        long byReferenceCount = queue.stream().filter(byReference).count();
        return new CaptureCounts(byValueCount, byReferenceCount);
    }

    public List<Trip> allTrips() {
        return Stream.concat(queue.stream(), archive.stream()).toList();
    }

    public List<Trip> urgentArchived() {
        return archive.stream().filter(Trip::urgent).toList();
    }

    public List<Money> archivedCosts() {
        return archive.stream().map(Trip::cost).toList();
    }

    public Money archivedTotal() {
        return Tariffs.total(archivedCosts());
    }

    public List<String> urgentDestinations() {
        return queue.stream()
                .filter(Trip::urgent)
                .map(Trip::destination)
                .toList();
    }

    public int eraseFreeFromArchive() {
        int before = archive.size();
        archive.removeIf(trip -> trip.cost().kopecks() == 0);
        return before - archive.size();
    }

    public void sortArchiveByCost() {
        archive.sort(Comparator.comparing(Trip::cost));
    }

    public static void sortFleetByCapacity(List<BaseVehicle> fleet) {
        fleet.sort(Comparator.comparingDouble(BaseVehicle::getCapacity));
    }

    public static boolean canTakeCargo(BaseVehicle vehicle, Cargo cargo) {
        return vehicle instanceof Assignable assignable
                && assignable.isAvailable()
                && assignable.canTake(cargo);
    }

    public static BaseVehicle firstSuitable(List<BaseVehicle> fleet, Cargo cargo) {
        return fleet.stream()
                .filter(vehicle -> canTakeCargo(vehicle, cargo))
                .findFirst()
                .orElse(null);
    }

    public static boolean hasSuitableVehicle(List<BaseVehicle> fleet, Cargo cargo) {
        return fleet.stream().anyMatch(vehicle -> canTakeCargo(vehicle, cargo));
    }

    public static List<BaseVehicle> availableVehicles(List<BaseVehicle> fleet) {
        return fleet.stream()
                .filter(vehicle -> vehicle.getState() == BaseVehicle.State.AVAILABLE)
                .toList();
    }

    public BaseVehicle pickVehicle(List<BaseVehicle> fleet, Cargo cargo) {
        return pickVehicle(fleet, cargo, false);
    }

    public BaseVehicle pickVehicle(List<BaseVehicle> fleet, Cargo cargo, boolean urgent) {
        return pickStrategy == null ? null : pickStrategy.pick(fleet, cargo, urgent);
    }

    public void setPickStrategy(PickStrategy strategy) {
        this.pickStrategy = strategy;
    }

    public int queueSize() {
        return queue.size();
    }

    public int archiveSize() {
        return archive.size();
    }

    public List<Trip> queue() {
        return Collections.unmodifiableList(queue);
    }

    public List<Trip> archive() {
        return Collections.unmodifiableList(archive);
    }
}
