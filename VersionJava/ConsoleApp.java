import logistics.Assignable;
import logistics.dispatch.Dispatcher;
import logistics.driver.Driver;
import logistics.exception.LogisticsException;
import logistics.fleet.Fleet;
import logistics.money.Money;
import logistics.order.Order;
import logistics.payment.Payment;
import logistics.service.LogisticsService;
import logistics.trip.Trip;
import logistics.utils.Algorithms;
import logistics.vehicle.BaseVehicle;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Scanner;



public final class ConsoleApp {
    private static final class InputClosed extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private final Scanner scanner;
    private final LogisticsService service = new LogisticsService();

    private ConsoleApp() {
        Charset charset = Charset.forName(System.getProperty("stdin.encoding", "UTF-8"));
        scanner = new Scanner(System.in, charset);
    }

    public static void run() {
        new ConsoleApp().loop();
    }

    private void loop() {
        System.out.println("=== Логистическая компания \"ГрузПоток\" - АРМ диспетчера ===");
        try {
            while (true) {
                printStatus();
                printMenu();
                int choice = readInt("Выберите пункт: ");
                System.out.println();
                try {
                    switch (choice) {
                        case 1 -> registerOrder();
                        case 2 -> showOrders();
                        case 3 -> startTransit();
                        case 4 -> deliverOrder();
                        case 5 -> cancelOrder();
                        case 6 -> fleetMenu();
                        case 7 -> driversMenu();
                        case 8 -> showCurrentWork();
                        case 9 -> showArchive();
                        case 10 -> surchargesMenu();
                        case 11 -> showStatistics();
                        case 0 -> {
                            System.out.println("Работа завершена");
                            return;
                        }
                        default -> System.out.println("Неверный пункт меню.");
                    }
                } catch (LogisticsException | IllegalArgumentException e) {
                    System.out.println("  ! " + e.getMessage());
                }
            }
        } catch (InputClosed e) {
            System.out.println("\nРабота завершена");
        }
    }

    // ------------------------------------------------------------------
    // Ввод
    // ------------------------------------------------------------------

    private String readLine(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        if (!scanner.hasNextLine()) {
            throw new InputClosed();
        }
        return scanner.nextLine().trim();
    }

    private int readInt(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("  Ошибка: введите целое число.");
            }
        }
    }

    private int readIntOrDefault(String prompt, int defaultValue) {
        while (true) {
            String line = readLine(prompt);
            if (line.isEmpty()) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("  Ошибка: введите целое число.");
            }
        }
    }

    private long readLong(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                return Long.parseLong(line);
            } catch (NumberFormatException e) {
                System.out.println("  Ошибка: введите целое число.");
            }
        }
    }

    private double readDouble(String prompt) {
        while (true) {
            String line = readLine(prompt).replace(',', '.');
            try {
                double value = Double.parseDouble(line);
                if (Double.isFinite(value)) {
                    return value;
                }
            } catch (NumberFormatException e) {
                // повторяем ввод
            }
            System.out.println("  Ошибка: введите число (например, 2.5).");
        }
    }

    private boolean readYesNo(String prompt, boolean defaultValue) {
        while (true) {
            String answer = readLine(prompt);
            if (answer.isEmpty()) {
                return defaultValue;
            }
            String lower = answer.toLowerCase(Locale.ROOT);
            if (lower.equals("да") || lower.equals("д") || lower.equals("yes")
                    || lower.equals("y") || lower.equals("1")) {
                return true;
            }
            if (lower.equals("нет") || lower.equals("н") || lower.equals("no")
                    || lower.equals("n") || lower.equals("0")) {
                return false;
            }
            System.out.println("  Ошибка: ответьте \"да\" или \"нет\".");
        }
    }

    private long readId(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                long value = Long.parseLong(line);
                if (value >= 0) {
                    return value;
                }
            } catch (NumberFormatException e) {
                // повторяем ввод
            }
            System.out.println("  Ошибка: введите номер (целое неотрицательное число).");
        }
    }

    private static boolean isFourDigits(String text) {
        if (text.length() != 4) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static String num(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    // ------------------------------------------------------------------
    // Отображение состояния
    // ------------------------------------------------------------------

    private void printOrder(Order order) {
        StringBuilder line = new StringBuilder();
        line.append("  #").append(order.getId())
                .append(" | ").append(order.isUrgent() ? "срочный" : "обычный")
                .append(" | ").append(order.getStateLabel())
                .append(" | ").append(num(order.getCargo().getWeightKg()))
                .append(" кг -> ").append(order.getCargo().getDestination());

        BaseVehicle vehicle = service.vehicleForOrder(order.getId());
        if (vehicle != null) {
            line.append(" | ТС: [").append(vehicle.getPlateNumber()).append("] ")
                    .append(vehicle.getType());
        }
        Driver driver = order.getDriver();
        if (driver != null) {
            line.append(" | водитель: ").append(driver.getFullName());
        }
        Optional<Trip> trip = service.findTrip(order.getId());
        trip.ifPresent(t -> line.append(" | стоимость: ").append(t.cost()));
        System.out.println(line);
    }

    private void printStatus() {
        Fleet<BaseVehicle> fleet = service.fleet();
        long freeDrivers = service.drivers().stream().filter(Driver::isAvailable).count();
        System.out.println();
        System.out.println("--- Заказов: " + service.orders().size()
                + " | ждут назначения: " + service.pendingCount()
                + " | свободных ТС: " + fleet.countAvailable() + " из " + fleet.size()
                + " | свободных водителей: " + freeDrivers + " из " + service.drivers().size()
                + " ---");
    }

    private void printMenu() {
        System.out.println("  1. Оформить новый заказ");
        System.out.println("  2. Реестр всех заказов (включая отменённые и доставленные)");
        System.out.println("  3. Перевести заказ в путь (назначен -> в пути)");
        System.out.println("  4. Доставить заказ и принять оплату (в пути -> доставлен)");
        System.out.println("  5. Отменить заказ");
        System.out.println("  6. Автопарк");
        System.out.println("  7. Водители");
        System.out.println("  8. Текущая работа: ожидающие заказы и активные рейсы");
        System.out.println("  9. Архив доставленных рейсов и финансы");
        System.out.println(" 10. Надбавки по направлениям");
        System.out.println(" 11. Сводка");
        System.out.println("  0. Выход");
    }

    // ------------------------------------------------------------------
    // Заказы
    // ------------------------------------------------------------------

    private void registerOrder() {
        System.out.println("\n--- Новый заказ ---");
        double weight = 0;
        while (weight <= 0) {
            weight = readDouble("Вес груза, кг: ");
            if (weight <= 0) {
                System.out.println("  Ошибка: вес должен быть больше нуля.");
            }
        }
        String destination = "";
        while (destination.isEmpty()) {
            destination = readLine("Пункт назначения: ");
            if (destination.isEmpty()) {
                System.out.println("  Ошибка: пункт назначения не может быть пустым.");
            }
        }
        boolean urgent = readYesNo("Срочный заказ? (да/нет) [нет]: ", false);
        int days = readIntOrDefault("Плановый срок доставки, дней [1]: ", 1);
        while (days < 1) {
            System.out.println("  Ошибка: срок доставки должен быть не меньше 1 дня.");
            days = readIntOrDefault("Плановый срок доставки, дней [1]: ", 1);
        }

        try {
            Order order = service.registerOrder(weight, destination, urgent, days);
            System.out.println();
            printOrder(order);
            if (order.getState() == Order.State.ASSIGNED) {
                System.out.println("Рейс назначен и поставлен в очередь.");
            } else {
                System.out.println("Свободного транспорта или водителя нет - заказ поставлен в очередь ожидания.");
                if (order.isUrgent()) {
                    System.out.println("Срочный заказ будет обслужен первым, как только освободится техника.");
                }
            }
        } catch (LogisticsException | IllegalArgumentException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    private void showOrders() {
        int pending = 0;
        int active = 0;
        int delivered = 0;
        int cancelled = 0;
        for (Order order : service.orders()) {
            switch (order.getState()) {
                case CREATED -> pending++;
                case ASSIGNED, IN_TRANSIT -> active++;
                case DELIVERED -> delivered++;
                case CANCELLED -> cancelled++;
            }
        }
        System.out.println("\n--- Реестр всех заказов: " + service.orders().size()
                + " (ожидают: " + pending + ", в работе: " + active
                + ", доставлено: " + delivered + ", отменено: " + cancelled + ") ---");
        if (service.orders().isEmpty()) {
            System.out.println("  Заказов пока нет.");
            return;
        }
        for (Order order : service.orders()) {
            printOrder(order);
        }
    }

    private void startTransit() {
        List<Order> assigned = new ArrayList<>();
        for (Order order : service.orders()) {
            if (order.getState() == Order.State.ASSIGNED) {
                assigned.add(order);
            }
        }
        if (assigned.isEmpty()) {
            System.out.println("\nНет назначенных заказов, готовых выйти в рейс.");
            return;
        }
        System.out.println("\n--- Назначенные заказы ---");
        for (Order order : assigned) {
            printOrder(order);
        }
        long id = readId("Номер заказа для отправки в путь (0 - отмена): ");
        if (id == 0) {
            return;
        }
        try {
            service.startTransit(id);
            System.out.println("Заказ #" + id + " переведён в статус \"в пути\".");
        } catch (LogisticsException | IllegalArgumentException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    private void deliverOrder() {
        List<Order> inTransit = new ArrayList<>();
        for (Order order : service.orders()) {
            if (order.getState() == Order.State.IN_TRANSIT) {
                inTransit.add(order);
            }
        }
        if (inTransit.isEmpty()) {
            System.out.println("\nНет заказов в статусе \"в пути\".");
            return;
        }
        System.out.println("\n--- Заказы в пути ---");
        for (Order order : inTransit) {
            printOrder(order);
        }
        long id = readId("Номер доставленного заказа (0 - отмена): ");
        if (id == 0) {
            return;
        }
        Order order = service.findOrder(id);
        if (order == null) {
            System.out.println("  ! Заказ #" + id + " не найден.");
            return;
        }
        if (order.getState() != Order.State.IN_TRANSIT) {
            System.out.println("  ! Заказ #" + id + " не находится в пути (статус: "
                    + order.getStateLabel() + ").");
            return;
        }
        Money cost = service.findTrip(id).map(Trip::cost).orElse(new Money(0));
        System.out.println("Стоимость рейса: " + cost);

        Payment payment;
        while (true) {
            System.out.print("Способ оплаты: 1 - наличные, 2 - карта, 3 - без оплаты (льгота), 0 - отмена: ");
            int method = readInt("");
            if (method == 0) {
                System.out.println("Доставка отменена.");
                return;
            }
            if (method == 1) {
                payment = new Payment.Cash(cost);
                break;
            }
            if (method == 2) {
                String digits = readLine("Последние 4 цифры карты: ");
                while (!isFourDigits(digits)) {
                    System.out.println("  Ошибка: нужно ровно 4 цифры.");
                    digits = readLine("Последние 4 цифры карты: ");
                }
                payment = new Payment.Card(cost, digits);
                break;
            }
            if (method == 3) {
                String reason = readLine("Причина (например, \"сотрудник\"): ");
                if (reason.isEmpty()) {
                    reason = "льгота";
                }
                payment = new Payment.Waiver(reason);
                break;
            }
            System.out.println("  Неверный пункт.");
        }

        try {
            Money paid = service.deliverOrder(id, payment);
            System.out.println();
            System.out.println("Заказ #" + id + " доставлен. Оплата: " + Payment.describe(payment));
            System.out.println("Поступило: " + paid);
            System.out.println("Водитель и транспорт освобождены; ожидающие заказы распределены автоматически.");
        } catch (LogisticsException | IllegalArgumentException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    private void cancelOrder() {
        List<Order> cancellable = new ArrayList<>();
        for (Order order : service.orders()) {
            if (order.getState() != Order.State.DELIVERED && order.getState() != Order.State.CANCELLED) {
                cancellable.add(order);
            }
        }
        if (cancellable.isEmpty()) {
            System.out.println("\nНет активных заказов для отмены.");
            return;
        }
        System.out.println("\n--- Активные заказы ---");
        for (Order order : cancellable) {
            printOrder(order);
        }
        long id = readId("Номер заказа для отмены (0 - отмена): ");
        if (id == 0) {
            return;
        }
        try {
            service.cancelOrder(id);
            System.out.println("Заказ #" + id + " отменён.");
            System.out.println("Освободившиеся ресурсы переданы ожидающим заказам.");
        } catch (LogisticsException | IllegalArgumentException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Автопарк
    // ------------------------------------------------------------------

    private void fleetMenu() {
        while (true) {
            System.out.println("\n--- Автопарк ---");
            System.out.println("  1. Показать автопарк");
            System.out.println("  2. Добавить грузовик");
            System.out.println("  3. Добавить фургон");
            System.out.println("  4. Отправить ТС на техосмотр");
            System.out.println("  5. Вернуть ТС с техосмотра");
            System.out.println("  0. Назад");
            int choice = readInt("Выбор: ");
            try {
                switch (choice) {
                    case 0 -> {
                        return;
                    }
                    case 1 -> showFleet();
                    case 2 -> addTruckDialog();
                    case 3 -> addVanDialog();
                    case 4 -> {
                        String plate = readLine("Госномер ТС для отправки на техосмотр: ");
                        service.sendVehicleToInspection(plate);
                        System.out.println("ТС отправлено на техосмотр. Ожидающие заказы перераспределены.");
                    }
                    case 5 -> {
                        String plate = readLine("Госномер ТС для возврата с техосмотра: ");
                        service.returnVehicleFromInspection(plate);
                        System.out.println("ТС прошло техосмотр и допущено к рейсам. Ожидающие заказы перераспределены.");
                    }
                    default -> System.out.println("  Неверный пункт.");
                }
            } catch (LogisticsException | IllegalArgumentException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    private void showFleet() {
        Fleet<BaseVehicle> fleet = service.fleet();
        System.out.println("\n--- Автопарк \"" + fleet.getName() + "\": " + fleet.size()
                + " ед., свободно " + fleet.countAvailable() + " ---");
        for (int i = 0; i < fleet.size(); i++) {
            BaseVehicle vehicle = fleet.get(i);
            String inspection = !(vehicle instanceof Assignable)
                    ? "не проводится (ремонтная единица)"
                    : (vehicle.passInspection() ? "пройден" : "не пройден");
            System.out.println("  " + (i + 1) + ". " + vehicle.describe()
                    + " | ТО: " + inspection);
        }
    }

    private void addTruckDialog() {
        System.out.println("\n--- Новый грузовик ---");
        String plate = readLine("Госномер: ");
        double capacity = readDouble("Грузоподъёмность, т (грузовик - свыше 5 т): ");
        int axles = readInt("Число осей: ");
        int year = readInt("Год выпуска: ");
        int policy;
        while (true) {
            policy = readIntOrDefault("Допуск груза (1 - стандартный, 2 - срочный +10%) [1]: ", 1);
            if (policy == 1 || policy == 2) {
                break;
            }
            System.out.println("  Ошибка: выберите 1 или 2.");
        }
        try {
            service.addTruck(plate, capacity, axles, year, policy == 2);
            System.out.println("Грузовик добавлен в автопарк (техосмотр пройден).");
        } catch (LogisticsException | IllegalArgumentException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    private void addVanDialog() {
        System.out.println("\n--- Новый фургон ---");
        String plate = readLine("Госномер: ");
        double capacity = readDouble("Грузоподъёмность, т (фургон - до 5 т включительно): ");
        int year = readInt("Год выпуска: ");
        double volume = readDouble("Объём кузова, м3: ");
        try {
            service.addVan(plate, capacity, year, volume);
            System.out.println("Фургон добавлен в автопарк (техосмотр пройден).");
        } catch (LogisticsException | IllegalArgumentException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Водители
    // ------------------------------------------------------------------

    private void driversMenu() {
        while (true) {
            System.out.println("\n--- Водители ---");
            System.out.println("  1. Показать водителей");
            System.out.println("  2. Нанять водителя");
            System.out.println("  3. Отправить водителя на отдых");
            System.out.println("  4. Вернуть водителя с отдыха");
            System.out.println("  0. Назад");
            int choice = readInt("Выбор: ");
            try {
                switch (choice) {
                    case 0 -> {
                        return;
                    }
                    case 1 -> showDrivers();
                    case 2 -> {
                        String name = readLine("ФИО водителя: ");
                        service.addDriver(name);
                        System.out.println("Водитель принят на работу. Ожидающие заказы перераспределены.");
                    }
                    case 3 -> {
                        showDrivers();
                        long id = readId("Номер водителя для отправки на отдых (0 - отмена): ");
                        if (id != 0) {
                            service.sendDriverToRest(id);
                        }
                    }
                    case 4 -> {
                        showDrivers();
                        long id = readId("Номер водителя для возврата с отдыха (0 - отмена): ");
                        if (id != 0) {
                            service.returnDriverToWork(id);
                            System.out.println("Водитель вернулся к работе.");
                        }
                    }
                    default -> System.out.println("  Неверный пункт.");
                }
            } catch (LogisticsException | IllegalArgumentException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    private void showDrivers() {
        long available = service.drivers().stream().filter(Driver::isAvailable).count();
        System.out.println("\n--- Водители: всего " + service.drivers().size()
                + ", свободно " + available + " ---");
        for (Driver driver : service.drivers()) {
            System.out.println("  " + driver);
        }
    }

    // ------------------------------------------------------------------
    // Текущая работа, архив, надбавки, сводка
    // ------------------------------------------------------------------

    private void showCurrentWork() {
        Dispatcher dispatcher = service.dispatcher();
        List<Order> pending = service.pendingOrders();
        List<String> urgentDestinations = dispatcher.urgentDestinations();

        System.out.println("\n--- Текущая работа диспетчера ---");
        System.out.println("Ожидают назначения (срочные впереди): " + pending.size());
        if (pending.isEmpty()) {
            System.out.println("  нет");
        } else {
            for (Order order : pending) {
                printOrder(order);
            }
        }

        System.out.println("Активные рейсы (назначен или в пути): " + dispatcher.queueSize()
                + ", из них срочных: " + urgentDestinations.size());
        if (dispatcher.queueSize() == 0) {
            System.out.println("  нет");
        } else {
            for (Trip trip : dispatcher.queue()) {
                StringBuilder line = new StringBuilder("  ").append(trip);
                Order order = service.findOrder(trip.orderId());
                if (order != null) {
                    line.append(" | статус заказа: ").append(order.getStateLabel());
                }
                System.out.println(line);
            }
            dispatcher.cheapestQueued().ifPresent(t ->
                    System.out.println("Самый дешёвый активный рейс: заказ #" + t.orderId() + " (" + t.cost() + ")"));
            System.out.println("Тяжёлых активных рейсов (от 5 т): " + dispatcher.countHeavyQueued());
            if (!urgentDestinations.isEmpty()) {
                System.out.println("Срочные направления: " + String.join(" ", urgentDestinations));
            }
        }
        System.out.println("Доставленные рейсы и оплаты - в пункте 9, все заказы (включая отменённые) - в пункте 2.");
    }

    private void showArchive() {
        Dispatcher dispatcher = service.dispatcher();
        System.out.println("\n--- Архив доставленных рейсов (" + dispatcher.archiveSize() + ") ---");
        if (dispatcher.archiveSize() == 0) {
            System.out.println("  Архив пуст.");
        } else {
            for (Trip trip : dispatcher.archive()) {
                System.out.println("  " + trip);
            }
        }
        System.out.println("Стоимость доставленных рейсов (по тарифам): " + dispatcher.archivedTotal());
        System.out.println("Поступило оплат: " + service.receivedTotal());
        dispatcher.heaviestArchived().ifPresent(t ->
                System.out.println("Самый тяжёлый доставленный рейс: заказ #" + t.orderId()
                        + " (" + num(t.weightKg()) + " кг)"));
        System.out.println("Срочных рейсов в архиве: " + dispatcher.urgentArchived().size());
    }

    private void surchargesMenu() {
        while (true) {
            var surcharges = service.dispatcher().surcharges();
            System.out.println("\n--- Надбавки за направление (" + surcharges.size() + ") ---");
            if (surcharges.isEmpty()) {
                System.out.println("  Надбавок нет.");
            }
            for (var entry : surcharges.entrySet()) {
                System.out.println("  " + entry.getKey() + " -> " + entry.getValue());
            }
            System.out.println("  1. Задать/изменить надбавку");
            System.out.println("  2. Удалить надбавку по направлению");
            System.out.println("  3. Удалить надбавки меньше заданной суммы");
            System.out.println("  0. Назад");
            int choice = readInt("Выбор: ");
            try {
                if (choice == 0) {
                    return;
                }
                if (choice == 1) {
                    String destination = readLine("Направление: ");
                    long rubles = readLong("Надбавка, руб.: ");
                    if (rubles <= 0) {
                        System.out.println("  Ошибка: надбавка должна быть больше нуля.");
                    } else {
                        service.setSurcharge(destination, Money.of(rubles));
                        System.out.println("Надбавка установлена.");
                    }
                } else if (choice == 2) {
                    String destination = readLine("Направление для удаления надбавки: ");
                    if (service.removeSurcharge(destination)) {
                        System.out.println("Надбавка удалена.");
                    } else {
                        System.out.println("Надбавка для этого направления не найдена.");
                    }
                } else if (choice == 3) {
                    long rubles = readLong("Удалять надбавки меньше суммы, руб.: ");
                    if (rubles <= 0) {
                        System.out.println("  Ошибка: сумма должна быть больше нуля.");
                    } else {
                        Money threshold = Money.of(rubles);
                        int removed = service.pruneSmallSurcharges(threshold);
                        System.out.println("Удалено надбавок: " + removed + " (меньше " + threshold + ")");
                    }
                } else {
                    System.out.println("  Неверный пункт.");
                }
            } catch (LogisticsException | IllegalArgumentException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    private void showStatistics() {
        int created = 0;
        int assigned = 0;
        int transit = 0;
        int delivered = 0;
        int cancelled = 0;
        for (Order order : service.orders()) {
            switch (order.getState()) {
                case CREATED -> created++;
                case ASSIGNED -> assigned++;
                case IN_TRANSIT -> transit++;
                case DELIVERED -> delivered++;
                case CANCELLED -> cancelled++;
            }
        }

        Fleet<BaseVehicle> fleet = service.fleet();
        long freeDrivers = service.drivers().stream().filter(Driver::isAvailable).count();
        double fleetShare = fleet.size() == 0
                ? 0.0
                : Algorithms.percent(fleet.countAvailable(), fleet.size());
        double driverShare = service.drivers().isEmpty()
                ? 0.0
                : Algorithms.percent(freeDrivers, service.drivers().size());
        Dispatcher dispatcher = service.dispatcher();

        System.out.println("\n--- Сводка ---");
        System.out.println("Заказы: всего " + service.orders().size()
                + " | создано " + created
                + " | назначено " + assigned
                + " | в пути " + transit
                + " | доставлено " + delivered
                + " | отменено " + cancelled);
        System.out.println("Автопарк: " + fleet.size() + " ед., свободно " + fleet.countAvailable()
                + " (" + String.format(Locale.ROOT, "%.1f", fleetShare) + "%)");
        System.out.println("Водители: " + service.drivers().size() + ", свободно " + freeDrivers
                + " (" + String.format(Locale.ROOT, "%.1f", driverShare) + "%)");
        System.out.println("Ожидают назначения: " + service.pendingCount()
                + " | активных рейсов: " + dispatcher.queueSize()
                + " | архив: " + dispatcher.archiveSize());
        System.out.println("Стоимость доставленных рейсов: " + dispatcher.archivedTotal()
                + " | поступило оплат: " + service.receivedTotal());
    }
}
