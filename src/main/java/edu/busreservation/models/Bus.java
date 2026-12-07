package edu.busreservation.models;

public class Bus {

    private int id;
    private String busNumber;
    private int capacity;
    private BusStatus status;

    public Bus(int id, String busNumber, int capacity, BusStatus status) {
        this.id = id;
        this.busNumber = busNumber;
        this.capacity = capacity;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getBusNumber() {
        return busNumber;
    }

    public void setBusNumber(String busNumber) {
        this.busNumber = busNumber;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public BusStatus getStatus() {
        return status;
    }

    public void setStatus(BusStatus status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return busNumber + " (" + capacity + " seats)";
    }
}
