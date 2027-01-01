package logistics.service;

import logistics.Assignable;
import logistics.cargo.Cargo;
import logistics.dispatch.Dispatcher;
import logistics.driver.Driver;
import logistics.exception.InvalidOrderStateException;
import logistics.exception.NegativeWeightException;
import logistics.exception.OverLoadException;
import logistics.fleet.Fleet;
import logistics.money.Money;
import logistics.order.Order;
import logistics.payment.Payment;
import logistics.policy.StandardCargoPolicy;
import logistics.policy.UrgentCargoPolicy;
import logistics.tariffs.Tariffs;
import logistics.trip.Trip;
import logistics.vehicle.BaseVehicle;
import logistics.vehicle.RepairVehicle;
import logistics.vehicle.Truck;
import logistics.vehicle.Van;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;


/**
 * Прикладной слой: связывает заказы, водителей, автопарк и диспетчер
 * в единый сценарий работы логистической компании.
 */
public class LogisticsService {
    private final Fleet<BaseVehicle> fleet = new Fleet<>("Автопарк");
    private final List<Driver> drivers = new ArrayList<>();
    private final Dispatcher dispatcher = new Dispatcher();
    private final List<Order> orders = new ArrayList<>();
    private final LinkedList<Long> pending = new LinkedList<>();
    private final Map<Long, BaseVehicle> orderVehicle = new HashMap<>();
    private final Map<Long, Integer> orderDays = new HashMap<>();
    private Money received = new Money(0);
    private long nextOrderId = 1;
    private long nextDriverId = 1;

    public LogisticsService() {
        // Обычный заказ получает самый компактный подходящий свободный автомобиль,
        // срочный - самый вместительный из подходящих (быстрее доставка).
        dispatcher.setPickStrategy((vehicles, cargo, urgent) -> {
            BaseVehicle best = null;
            for (BaseVehicle candidate : vehicles) {
                if (!Dispatcher.canTakeCargo(candidate, cargo)) {
                    continue;
                }
                if (best == null
                        || (urgent && candidate.getCapacity() > best.getCapacity())
                        || (!urgent && candidate.getCapacity() < best.getCapacity())) {
                    best = candidate;
                }
            }
            return best;
        });

        Fleet<Truck> trucks = new Fleet<>("Грузовики");
        trucks.add(new Truck("B456CD", 8.0, 3, 2021, new StandardCargoPolicy()));
        trucks.add(new Truck("G222GG", 12.0, 5, 2022, new UrgentCargoPolicy()));
        fleet.takeAll(trucks);

        Fleet<Van> vans = new Fleet<>("Фургоны");
        vans.add(new Van("D222BB", 3.0, 2023, 12.0));
        fleet.takeAll(vans);

        fleet.add(new RepairVehicle("A111AA", 5.0, 2018));

        drivers.add(new Driver(nextDriverId++, "Иванов Иван Иванович"));
        drivers.add(new Driver(nextDriverId++, "Петров Пётр Петрович"));
        drivers.add(new Driver(nextDriverId++, "Сидоров Сергей Сергеевич"));

        dispatcher.setSurcharge("Сочи", Money.of(700));
        dispatcher.setSurcharge("Казань", Money.of(250));
    }

    // ------------------------------------------------------------------
    // Жизненный цикл заказа
    // ------------------------------------------------------------------

    public Order registerOrder(double weightKg, String destination, boolean urgent, int days) {
        if (weightKg < 0) {
            throw new NegativeWeightException(weightKg);
        }
        String destinationText = destination == null ? "" : destination.trim();
        if (destinationText.isEmpty()) {
            throw new IllegalArgumentException("не указан пункт назначения");
        }
        if (days < 0) {
            throw new IllegalArgumentException("срок доставки не может быть отрицательным");
        }

        // Принципиальная проверка: груз должно быть способно взять хотя бы одно ТС автопарка
        // (с учётом политики допуска конкретного грузовика).
        Cargo probe = new Cargo(weightKg, destinationText);
        boolean canBeCarried = false;
        for (BaseVehicle vehicle : fleet.items()) {
            if (vehicle instanceof Assignable assignable && assignable.canCarry(probe)) {
                canBeCarried = true;
                break;
            }
        }
        if (!canBeCarried) {
            double maxCapacityTons = 0;
            for (BaseVehicle vehicle : fleet.items()) {
                if (vehicle instanceof Assignable) {
                    maxCapacityTons = Math.max(maxCapacityTons, vehicle.getCapacity());
                }
            }
            throw new OverLoadException(weightKg, maxCapacityTons);
        }

        Order order = new Order(nextOrderId++, urgent, weightKg, destinationText);
        orders.add(order);
        orderDays.put(order.getId(), days);
        if (!tryAssign(order)) {
            enqueuePending(order.getId());
        }
        return order;
    }

    public void startTransit(long orderId) {
        requireOrder(orderId).startTransit();
    }

    public Money deliverOrder(long orderId, Payment payment) {
        Order order = requireOrder(orderId);
        if (findQueuedTrip(orderId).isEmpty()) {
            throw new InvalidOrderStateException("рейс заказа id=" + orderId + " не найден в очереди");
        }
        if (order.getState() != Order.State.IN_TRANSIT) {
            throw new InvalidOrderStateException("заказ id=" + orderId + " не в пути, нельзя доставить");
        }

        order.deliver();

        BaseVehicle vehicle = orderVehicle.remove(orderId);
        if (vehicle instanceof Assignable assignable) {
            assignable.completeTrip();
        }
        dispatcher.complete(orderId);

        Money paid = Payment.received(payment);
        received = received.plus(paid);
        orderDays.remove(orderId);
        processPending();
        return paid;
    }

    public void cancelOrder(long orderId) {
        Order order = requireOrder(orderId);
        Order.State previous = order.getState();
        order.cancel();

        if (previous == Order.State.CREATED) {
            pending.remove(Long.valueOf(orderId));
            orderDays.remove(orderId);
            return;
        }

        BaseVehicle vehicle = orderVehicle.remove(orderId);
        if (vehicle instanceof Assignable assignable) {
            assignable.completeTrip();
        }
        findQueuedTrip(orderId).ifPresent(dispatcher::removeQueued);
        orderDays.remove(orderId);
        processPending();
    }

    // ------------------------------------------------------------------
    // Автопарк
    // ------------------------------------------------------------------

    public void addTruck(String plateNumber, double capacity, int axles, int year, boolean urgentPolicy) {
        String plate = normalizePlate(plateNumber);
        if (plate.isEmpty()) {
            throw new IllegalArgumentException("не указан госномер");
        }
        if (capacity <= 5.0) {
            throw new IllegalArgumentException("грузовик: грузоподъёмность должна быть больше 5 т");
        }
        if (axles < 2) {
            throw new IllegalArgumentException("у грузовика должно быть не менее двух осей");
        }
        if (year < 1980 || year > 2100) {
            throw new IllegalArgumentException("некорректный год выпуска");
        }
        if (findVehicle(plate) != null) {
            throw new IllegalArgumentException("транспорт с госномером " + plate + " уже есть в автопарке");
        }

        fleet.add(new Truck(plate, capacity, axles, year,
                urgentPolicy ? new UrgentCargoPolicy() : new StandardCargoPolicy()));
        processPending();
    }

    public void addVan(String plateNumber, double capacity, int year, double volume) {
        String plate = normalizePlate(plateNumber);
        if (plate.isEmpty()) {
            throw new IllegalArgumentException("не указан госномер");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("грузоподъёмность должна быть больше нуля");
        }
        if (capacity > 5.0) {
            throw new IllegalArgumentException("фургон: грузоподъёмность не может превышать 5 т");
        }
        if (volume <= 0) {
            throw new IllegalArgumentException("объём кузова должен быть больше нуля");
        }
        if (year < 1980 || year > 2100) {
            throw new IllegalArgumentException("некорректный год выпуска");
        }
        if (findVehicle(plate) != null) {
            throw new IllegalArgumentException("транспорт с госномером " + plate + " уже есть в автопарке");
        }

        fleet.add(new Van(plate, capacity, year, volume));
        processPending();
    }

    public void sendVehicleToInspection(String plateNumber) {
        String plate = normalizePlate(plateNumber);
        BaseVehicle vehicle = findVehicle(plate);
        if (vehicle == null) {
            throw new IllegalArgumentException("транспорт с госномером " + plate + " не найден");
        }
        if (vehicle.getState() == BaseVehicle.State.ON_TRIP) {
            throw new InvalidOrderStateException("транспорт " + plate + " в рейсе, нельзя отправить на техосмотр");
        }
        if (vehicle.getState() == BaseVehicle.State.IN_REPAIR) {
            throw new InvalidOrderStateException("транспорт " + plate + " уже на техосмотре");
        }
        vehicle.setInspectionPassed(false);
        vehicle.setState(BaseVehicle.State.IN_REPAIR);
    }

    public void returnVehicleFromInspection(String plateNumber) {
        String plate = normalizePlate(plateNumber);
        BaseVehicle vehicle = findVehicle(plate);
        if (vehicle == null) {
            throw new IllegalArgumentException("транспорт с госномером " + plate + " не найден");
        }
        if (!(vehicle instanceof Assignable)) {
            throw new InvalidOrderStateException("ремонтная единица " + plate + " не проходит техосмотр");
        }
        if (vehicle.getState() != BaseVehicle.State.IN_REPAIR) {
            throw new InvalidOrderStateException("транспорт " + plate + " не находится на техосмотре");
        }
        vehicle.setState(BaseVehicle.State.AVAILABLE);
        vehicle.setInspectionPassed(true);
        processPending();
    }

    // ------------------------------------------------------------------
    // Водители
    // ------------------------------------------------------------------

    public void addDriver(String fullName) {
        String name = fullName == null ? "" : fullName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("не указано ФИО водителя");
        }
        drivers.add(new Driver(nextDriverId++, name));
        processPending();
    }

    public void sendDriverToRest(long driverId) {
        requireDriver(driverId).goToRest();
    }

    public void returnDriverToWork(long driverId) {
        Driver driver = requireDriver(driverId);
        if (driver.getState() != Driver.State.RESTING) {
            throw new InvalidOrderStateException("водитель " + driver.getFullName() + " не находится на отдыхе");
        }
        driver.setState(Driver.State.AVAILABLE);
        processPending();
    }

    // ------------------------------------------------------------------
    // Надбавки по направлениям
    // ------------------------------------------------------------------

    public void setSurcharge(String destination, Money surcharge) {
        String name = destination == null ? "" : destination.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("не указано направление");
        }
        if (surcharge.kopecks() <= 0) {
            throw new IllegalArgumentException("надбавка должна быть больше нуля");
        }
        dispatcher.setSurcharge(name, surcharge);
    }

    public boolean removeSurcharge(String destination) {
        String name = destination == null ? "" : destination.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("не указано направление");
        }
        return dispatcher.removeSurcharge(name);
    }

    public int pruneSmallSurcharges(Money minimum) {
        return dispatcher.pruneSmallSurcharges(minimum);
    }

    // ------------------------------------------------------------------
    // Состояние (для интерфейса и отчётов)
    // ------------------------------------------------------------------

    public Fleet<BaseVehicle> fleet() {
        return fleet;
    }

    public List<Driver> drivers() {
        return Collections.unmodifiableList(drivers);
    }

    public List<Order> orders() {
        return Collections.unmodifiableList(orders);
    }

    public Dispatcher dispatcher() {
        return dispatcher;
    }

    public Money receivedTotal() {
        return received;
    }

    public int pendingCount() {
        return pending.size();
    }

    public Order findOrder(long orderId) {
        for (Order order : orders) {
            if (order.getId() == orderId) {
                return order;
            }
        }
        return null;
    }

    public Optional<Trip> findTrip(long orderId) {
        for (Trip trip : dispatcher.queue()) {
            if (trip.orderId() == orderId) {
                return Optional.of(trip);
            }
        }
        for (Trip trip : dispatcher.archive()) {
            if (trip.orderId() == orderId) {
                return Optional.of(trip);
            }
        }
        return Optional.empty();
    }

    public BaseVehicle vehicleForOrder(long orderId) {
        return orderVehicle.get(orderId);
    }

    /** Ожидающие назначения заказы в порядке приоритета (срочные впереди). */
    public List<Order> pendingOrders() {
        List<Order> result = new ArrayList<>();
        for (Long orderId : pending) {
            Order order = findOrder(orderId);
            if (order != null) {
                result.add(order);
            }
        }
        return Collections.unmodifiableList(result);
    }

    // ------------------------------------------------------------------
    // Внутренняя логика распределения
    // ------------------------------------------------------------------

    private Order requireOrder(long orderId) {
        Order order = findOrder(orderId);
        if (order == null) {
            throw new InvalidOrderStateException("заказ id=" + orderId + " не найден");
        }
        return order;
    }

    private Driver requireDriver(long driverId) {
        for (Driver driver : drivers) {
            if (driver.getId() == driverId) {
                return driver;
            }
        }
        throw new InvalidOrderStateException("водитель id=" + driverId + " не найден");
    }

    private BaseVehicle findVehicle(String plateNumber) {
        for (BaseVehicle vehicle : fleet.items()) {
            if (vehicle.getPlateNumber().equals(plateNumber)) {
                return vehicle;
            }
        }
        return null;
    }

    private Driver findAvailableDriver() {
        for (Driver driver : drivers) {
            if (driver.isAvailable()) {
                return driver;
            }
        }
        return null;
    }

    private Optional<Trip> findQueuedTrip(long orderId) {
        for (Trip trip : dispatcher.queue()) {
            if (trip.orderId() == orderId) {
                return Optional.of(trip);
            }
        }
        return Optional.empty();
    }

    private boolean tryAssign(Order order) {
        if (order.getState() != Order.State.CREATED) {
            return false;
        }
        Driver driver = findAvailableDriver();
        if (driver == null) {
            return false;
        }
        BaseVehicle vehicle = dispatcher.pickVehicle(fleet.items(), order.getCargo(), order.isUrgent());
        if (!(vehicle instanceof Assignable assignable)) {
            return false;
        }

        order.assignDriver(driver);
        assignable.assignTo(order.getId());
        orderVehicle.put(order.getId(), vehicle);

        Trip draft = new Trip(order.getId(), vehicle.getPlateNumber(),
                order.getCargo().getDestination(), order.getCargo().getWeightKg(),
                order.isUrgent(), false, new Money(0));
        Money cost = Tariffs.tripCost(draft, orderDays.getOrDefault(order.getId(), 1))
                .plus(dispatcher.surchargeFor(draft.destination()));
        dispatcher.enqueue(new Trip(draft.orderId(), draft.plateNumber(), draft.destination(),
                draft.weightKg(), draft.urgent(), false, cost));
        return true;
    }

    private void enqueuePending(long orderId) {
        Order order = findOrder(orderId);
        if (order == null) {
            return;
        }
        if (!order.isUrgent()) {
            pending.addLast(orderId);
            return;
        }

        ListIterator<Long> iterator = pending.listIterator();
        while (iterator.hasNext()) {
            Order queued = findOrder(iterator.next());
            if (queued != null && !queued.isUrgent()) {
                iterator.previous();
                iterator.add(orderId);
                return;
            }
        }
        pending.addLast(orderId);
    }

    private void processPending() {
        boolean progress = true;
        while (progress) {
            progress = false;
            ListIterator<Long> iterator = pending.listIterator();
            while (iterator.hasNext()) {
                Order order = findOrder(iterator.next());
                if (order != null && tryAssign(order)) {
                    iterator.remove();
                    progress = true;
                }
            }
        }
    }

    private static String normalizePlate(String plateNumber) {
        if (plateNumber == null) {
            return "";
        }
        return plateNumber.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }
}
