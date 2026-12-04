package logistics.fleet;

import logistics.Assignable;
import java.util.ArrayList;
import java.util.List;


public class Fleet<T extends Assignable> {
    private final String name;
    private final List<T> items = new ArrayList<>();

    public Fleet(String name) {
        this.name = name;
    }

    public void add(T item) {
        items.add(item);
    }

    public T get(int index) {
        return items.get(index);
    }

    public int size() {
        return items.size();
    }

    public int countAvailable() {
        int count = 0;
        for (T item : items) {
            if (item.isAvailable()) {
                ++count;
            }
        }
        return count;
    }

    public List<T> releaseAll() {
        List<T> released = new ArrayList<>(items);
        items.clear();
        return released;
    }

    public <U extends T> void takeAll(Fleet<U> other) {
        items.addAll(other.releaseAll());
    }

    public String getName() {
        return name;
    }
}