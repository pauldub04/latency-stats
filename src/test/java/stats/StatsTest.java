package stats;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatsTest {
    @Test
    void sortsSamplesAndKeepsFractionalMean() {
        var result = Stats.calculate(new int[]{10, 0, 3, 5});
        assertEquals(new Stats(4, 0, 10, 4.5, 3, 10, 10), result);
    }

    @Test
    void usesNearestRankForEachPercentile() {
        var result = Stats.calculate(IntStream.rangeClosed(1, 100).toArray());
        assertEquals(new Stats(100, 1, 100, 50.5, 50, 95, 99), result);
    }

    @Test
    void singleSampleDefinesAllPercentiles() {
        assertEquals(new Stats(1, 7, 7, 7, 7, 7, 7), Stats.calculate(new int[]{7}));
    }
}
