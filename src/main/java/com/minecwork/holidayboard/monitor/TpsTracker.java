package com.minecwork.holidayboard.monitor;

/**
 * A rolling TPS average over a fixed window.
 *
 * <p>Paper's own {@code Bukkit.getTPS()} keeps one, five and fifteen minute averages, which are
 * too slow to move when an admin is watching for lag, and which only refresh every hundred ticks.
 * This tracker instead samples the server's live one minute rate once a second and averages those
 * samples, so a thirty second window reacts within a second of the samples it holds.
 *
 * <p>Samples are keyed by wall clock time rather than by tick count, so a stalled server still
 * ages its old samples out instead of freezing the average.
 */
public final class TpsTracker {

    private final long[] timestamps;
    private final double[] values;
    private int cursor;
    private int size;

    /**
     * @param windowSeconds how much history the average covers
     */
    public TpsTracker(int windowSeconds) {
        int capacity = Math.max(1, windowSeconds);
        this.timestamps = new long[capacity];
        this.values = new double[capacity];
    }

    /** Records one observation of the live TPS. */
    public void sample(double tps, long nowMillis) {
        double value = Double.isFinite(tps) ? Math.max(0.0D, Math.min(20.0D, tps)) : 20.0D;
        timestamps[cursor] = nowMillis;
        values[cursor] = value;
        cursor = (cursor + 1) % values.length;
        if (size < values.length) {
            size++;
        }
    }

    /**
     * The average over every sample inside the window.
     *
     * @param fallback returned when nothing has been sampled yet
     */
    public double average(long nowMillis, double fallback) {
        if (size == 0) {
            return fallback;
        }
        long cutoff = nowMillis - (long) values.length * 1000L;
        double sum = 0.0D;
        int counted = 0;
        for (int i = 0; i < size; i++) {
            int index = (cursor - 1 - i + values.length * 2) % values.length;
            if (timestamps[index] < cutoff) {
                break;
            }
            sum += values[index];
            counted++;
        }
        return counted == 0 ? fallback : sum / counted;
    }

    /** How many samples currently sit inside the window. */
    public int sampleCount(long nowMillis) {
        long cutoff = nowMillis - (long) values.length * 1000L;
        int counted = 0;
        for (int i = 0; i < size; i++) {
            int index = (cursor - 1 - i + values.length * 2) % values.length;
            if (timestamps[index] < cutoff) {
                break;
            }
            counted++;
        }
        return counted;
    }

    /** Window length in seconds. */
    public int windowSeconds() {
        return values.length;
    }
}
