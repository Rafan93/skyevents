package com.rafan.skyevents.events;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class EventSession {

    private final EventType type;
    private final long startMillis;
    private final long endMillis;
    private final Map<UUID, Double> points = new ConcurrentHashMap<>();
    private final List<Integer> warningsLeftSeconds;

    public EventSession(EventType type, long durationMillis, List<Integer> warningTimesSeconds) {
        this.type = type;
        this.startMillis = System.currentTimeMillis();
        this.endMillis = startMillis + durationMillis;
        this.warningsLeftSeconds = new ArrayList<>(warningTimesSeconds);
        this.warningsLeftSeconds.sort((a, b) -> Integer.compare(b, a));
    }

    public EventType getType() {
        return type;
    }

    public long getEndMillis() {
        return endMillis;
    }

    public long getRemainingMillis() {
        return Math.max(0, endMillis - System.currentTimeMillis());
    }

    public long getTotalDurationMillis() {
        return endMillis - startMillis;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= endMillis;
    }

    public void addPoints(UUID uuid, double amount) {
        points.merge(uuid, amount, Double::sum);
    }

    public double getPoints(UUID uuid) {
        return points.getOrDefault(uuid, 0.0);
    }

    /**
     * Consumes and returns the next warning threshold (in seconds remaining) that has
     * just been crossed, or -1 if none is due yet. Warnings are configured in descending
     * order, so we always compare against the smallest one still pending.
     */
    public int pollDueWarningSeconds() {
        if (warningsLeftSeconds.isEmpty()) {
            return -1;
        }
        long remainingSeconds = getRemainingMillis() / 1000L;
        int next = warningsLeftSeconds.get(0);
        if (remainingSeconds <= next) {
            warningsLeftSeconds.remove(0);
            return next;
        }
        return -1;
    }

    public List<Map.Entry<UUID, Double>> getRanking() {
        List<Map.Entry<UUID, Double>> list = new ArrayList<>(points.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list;
    }
}
