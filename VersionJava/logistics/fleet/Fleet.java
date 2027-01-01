package logistics.fleet;

import logistics.vehicle.BaseVehicle;

import java.util.ArrayList;
import java.util.List;


public class Fleet<T extends BaseVehicle> {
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

    public List<T> items() {
        return items;
    }

    public int size() {
        return items.size();
    }

    public int countAvailable() {
        return (int) items.stream()
                .filter(item -> item.getState() == BaseVehicle.State.AVAILABLE)
                .count();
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