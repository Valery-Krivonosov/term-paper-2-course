package logistics.money;


public record Money(long kopecks) implements Comparable<Money> {

    public static Money of(long rubles) {
        return new Money(rubles * 100);
    }

    public static Money of(long rubles, int kopecks) {
        return new Money(rubles * 100 + kopecks);
    }

    public Money plus(Money other) {
        return new Money(kopecks + other.kopecks);
    }

    public Money times(int count) {
        return new Money(kopecks * count);
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(kopecks, other.kopecks);
    }

    @Override
    public String toString() {
        return String.format("%d,%02d руб.", kopecks / 100, kopecks % 100);
    }
}
