import logistics.Assignable;
import logistics.fleet.Fleet;
import logistics.money.Money;
import logistics.policy.StandardCargoPolicy;
import logistics.policy.UrgentCargoPolicy;
import logistics.utils.Algorithms;
import logistics.vehicle.BaseVehicle;
import logistics.vehicle.Truck;
import logistics.vehicle.Van;

import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        System.out.println("\n=========================== 1. Перегрузка find ===========================");
        List<BaseVehicle> fleet = new ArrayList<>();
        fleet.add(new Truck("B456CD", 8.0, 3, 2021, new StandardCargoPolicy()));
        fleet.add(new Van("D222BB", 3.0, 2023, 12.0));
        fleet.add(new Truck("E333EE", 5.0, 4, 2020, new StandardCargoPolicy()));

        BaseVehicle byPlate = Algorithms.find(fleet, "B456CD");
        if (byPlate != null) {
            System.out.println("по номеру: " + byPlate.getType() + " id=" + byPlate.getId());
        }
        BaseVehicle byId = Algorithms.find(fleet, 1001);
        if (byId != null) {
            System.out.println("по id: " + byId.getType() + " " + byId.getPlateNumber());
        }


        System.out.println("\n=========================== 2. Перегрузка конструктора Truck ===========================");
        Truck withPolicy = new Truck("F111FF", 7.0, 3, 2021, new UrgentCargoPolicy());
        Truck withoutPolicy = new Truck("G222GG", 7.0, 3, 2021, new StandardCargoPolicy());
        System.out.println("с urgent объектом поведения: " + withPolicy.describe());
        System.out.println("сo standard объектом поведения: " + withoutPolicy.describe());


        System.out.println("\n=========================== 3. Money (record класс) ===========================");
        Money fine = Money.of(10);
        Money deposit = Money.of(250, 50);
        Money total = fine.times(12).plus(deposit);
        System.out.println("штраф за 12 дней + залог: " + total);
        System.out.println("fine < deposit: " + (fine.compareTo(deposit) < 0));
        System.out.println("fine == Money.of(10): " + fine.equals(Money.of(10)));
        System.out.println("fine == Money.of(11): " + fine.equals(Money.of(11)));


        System.out.println("\n=========================== 4. Сравнение == и equals ===========================");
        Money a = new Money(1000);
        Money b = new Money(1000);
        System.out.println("a == b (ссылки): " + (a == b));
        System.out.println("a.equals(b) (содержимое): " + a.equals(b));

      
        System.out.println("\n=========================== 5. Алгоритм подсчета доли ===========================");
        System.out.println("3 из 12: " + Algorithms.percent(3, 12) + "%");
        System.out.println("1.5 из 6.0: " + Algorithms.percent(1.5, 6.0) + "%");
//Algorithms.percent("3", "12"); 

        System.out.println("\n=========================== 6. Каталог типов T реализующих интерфейс Assignable ===========================");
        Fleet<Truck> trucks = new Fleet<>("Грузовики");
        trucks.add(new Truck("H111HH", 8.0, 3, 2021, new StandardCargoPolicy()));
        trucks.add(new Truck("I222II", 6.0, 4, 2022, new StandardCargoPolicy()));

        System.out.println(trucks.getName() + ": " + trucks.countAvailable()
                                               + " из " + trucks.size() + " свободны");
        System.out.println("первый: " + trucks.get(0).describe());

        Fleet<Assignable> forLending = new Fleet<>("Выдача на рейс");
        forLending.add(new Truck("J333JJ", 7.0, 3, 2020, new StandardCargoPolicy()));
        forLending.takeAll(trucks);
        System.out.println(forLending.getName() + ": " + forLending.size()
                                            + ", грузовиков осталось: " + trucks.size());
    }
}
