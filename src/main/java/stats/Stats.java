package stats;

import java.util.Arrays;

record Stats(int count, int min, int max, double mean, int p50, int p95, int p99) {
    static Stats calculate(int[] values) {
        if (values.length == 0) {
            throw new IllegalArgumentException("Empty sample");
        }
        Arrays.sort(values);
        if (values[0] < 0) {
            throw new IllegalArgumentException("Negative latency");
        }
        int n = values.length;
        double mean = Arrays.stream(values).average().orElseThrow();
        return new Stats(n, values[0], values[n - 1], mean,
                percentile(values, 50), percentile(values, 95), percentile(values, 99));
    }

    private static int percentile(int[] sorted, int p) {
        int rank = (int) Math.ceil((double) p * sorted.length / 100);
        return sorted[rank - 1];
    }
}
