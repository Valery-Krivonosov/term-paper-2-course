package logistics.tariffs;


import logistics.money.Money;
import logistics.trip.Trip;
import java.util.Arrays;
import java.util.List;


public final class Tariffs {
    private Tariffs() {
    }

    public static final Money[] DAILY_RATE = {
        Money.of(100),
        Money.of(250),
    };

    public static Money dailyRate(boolean urgent) {
        return DAILY_RATE[urgent ? 1 : 0];
    }

    public static Money tripCost(Trip trip, int days) {
        return dailyRate(trip.urgent()).times(days);
    }

    public static Money total(Money[] amounts) {
        return Arrays.stream(amounts).reduce(new Money(0), Money::plus);
    }

    public static Money total(List<Money> amounts) {
        return amounts.stream().reduce(new Money(0), Money::plus);
    }
}
