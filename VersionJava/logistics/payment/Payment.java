package logistics.payment;

import logistics.money.Money;


public sealed interface Payment permits Payment.Cash, Payment.Card, Payment.Waiver {

    record Cash(Money amount) implements Payment {
    }

    record Card(Money amount, String lastDigits) implements Payment{
    }

    record Waiver(String reason) implements Payment {
    }
    
    static String describe(Payment payment) {
        return switch (payment) {
            case Cash cash -> "наличными " + cash.amount();
            case Card card -> "картой *" + card.lastDigits() + " " + card.amount();
            case Waiver waiver -> "списан: " + waiver.reason();
        };
    }

    static Money received(Payment payment) {
        return switch (payment) {
            case Cash cash -> cash.amount();
            case Card card -> card.amount();
            case Waiver _ -> new Money(0);
        };
    }
}
