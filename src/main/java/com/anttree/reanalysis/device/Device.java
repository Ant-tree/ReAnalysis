package com.anttree.reanalysis.device;

/**
 * ADB로 연결된 디바이스.
 */
public final class Device {

    private final String serial;
    private final String state;
    private final String model;

    public Device(String serial, String state, String model) {
        this.serial = serial;
        this.state = state;
        this.model = model;
    }

    public String serial() {
        return serial;
    }

    public boolean isReady() {
        return "device".equals(state);
    }

    @Override
    public String toString() {
        String name = model.isEmpty() ? serial : model + " (" + serial + ")";
        return isReady() ? name : name + " - " + state;
    }
}
