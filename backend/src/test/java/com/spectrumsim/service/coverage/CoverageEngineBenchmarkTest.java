package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import com.spectrumsim.config.CoverageProperties;
import com.spectrumsim.entity.TowerType;
import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import com.spectrumsim.service.coverage.CoverageModel.TowerSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Sequential vs parallel coverage calculation (docs/coverage-concepts.md, section 7).
 * <p>
 * Tagged "benchmark" and excluded from the normal build: timings on shared CI machines are noisy, and a
 * benchmark should never fail a build. Run it on purpose with:
 * <pre>./mvnw test -Dgroups=benchmark -Dsurefire.excludedGroups= -Dtest=CoverageEngineBenchmarkTest</pre>
 * Method: warm-up runs first (so the JIT compiler has optimised the code), then the median of several
 * measured runs. Results are printed and written to target/benchmark/coverage-benchmark.md.
 */
@Tag("benchmark")
class CoverageEngineBenchmarkTest {

    private static final int WARMUP_RUNS = 3;
    private static final int MEASURED_RUNS = 7;

    private record Scenario(String name, Area area, double cellSizeMeters, int maxCells, int towerCount) {
    }

    private record Measurement(Scenario scenario, int cells, int towers, double sequentialMs, double parallelMs) {

        double speedup() {
            return sequentialMs / parallelMs;
        }
    }

    @Test
    void sequentialVersusParallel() throws IOException {
        List<Scenario> scenarios = List.of(
                // Default project around Trivandrum: ~22 km square, 200 m cells
                new Scenario("Small (default project)", new Area(8.42, 76.84, 8.62, 77.04), 200, 40_000, 8),
                // Same area at 50 m resolution with a dense plan
                new Scenario("Typical (fine grid)", new Area(8.42, 76.84, 8.62, 77.04), 50, 250_000, 40),
                // ~50 km square at 100 m, a big metro plan
                new Scenario("Large (metro area)", new Area(8.30, 76.70, 8.75, 77.15), 100, 250_000, 150),
                // Worst case the API allows: the largest project (2° × 2°) with the most towers (500) and the
                // production settings, where the 40 000-cell cap makes the cells ~1.1 km wide
                new Scenario("Worst case (2° × 2°, 500 towers)", new Area(8.0, 76.0, 10.0, 78.0), 200, 40_000, 500));

        List<Measurement> measurements = new ArrayList<>();
        for (Scenario scenario : scenarios) {
            measurements.add(measure(scenario));
        }

        String report = report(measurements);
        System.out.println(report);
        Path file = Path.of("target", "benchmark", "coverage-benchmark.md");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
    }

    private Measurement measure(Scenario scenario) {
        CoverageEngine engine = new CoverageEngine(
                new CoverageProperties(scenario.cellSizeMeters(), scenario.maxCells(), 40, -85, -100));
        List<TowerSource> towers = randomTowers(scenario.area(), scenario.towerCount());

        // Correctness first: both ways must give exactly the same grid
        Result sequential = engine.compute(scenario.area(), towers, false);
        Result parallel = engine.compute(scenario.area(), towers, true);
        assertThat(parallel.cells()).isEqualTo(sequential.cells());

        for (int i = 0; i < WARMUP_RUNS; i++) {
            engine.compute(scenario.area(), towers, false);
            engine.compute(scenario.area(), towers, true);
        }
        double[] sequentialMs = new double[MEASURED_RUNS];
        double[] parallelMs = new double[MEASURED_RUNS];
        for (int i = 0; i < MEASURED_RUNS; i++) {
            // Alternate the order so neither mode always benefits from a warmer CPU
            if (i % 2 == 0) {
                sequentialMs[i] = timeMs(() -> engine.compute(scenario.area(), towers, false));
                parallelMs[i] = timeMs(() -> engine.compute(scenario.area(), towers, true));
            } else {
                parallelMs[i] = timeMs(() -> engine.compute(scenario.area(), towers, true));
                sequentialMs[i] = timeMs(() -> engine.compute(scenario.area(), towers, false));
            }
        }
        return new Measurement(scenario, sequential.totalCells(), towers.size(), median(sequentialMs),
                median(parallelMs));
    }

    /** Towers spread over the area with a fixed seed, so every run uses the same plan. */
    private static List<TowerSource> randomTowers(Area area, int count) {
        Random random = new Random(42);
        TowerType[] types = TowerType.values();
        List<TowerSource> towers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            TowerType type = types[i % types.length];
            double lat = area.minLat() + random.nextDouble() * (area.maxLat() - area.minLat());
            double lng = area.minLng() + random.nextDouble() * (area.maxLng() - area.minLng());
            towers.add(new TowerSource(lat, lng, type.defaultTransmitPowerDbm(), type.antennaGainDbi(),
                    type.defaultFrequencyMHz(), type.defaultRangeKm()));
        }
        return towers;
    }

    private static double timeMs(Runnable work) {
        long start = System.nanoTime();
        work.run();
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    private static double median(double[] values) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }

    private static String report(List<Measurement> measurements) {
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT, "Machine: %s, %d CPU cores, Java %s%n%n",
                System.getProperty("os.arch") + " " + System.getProperty("os.name"),
                Runtime.getRuntime().availableProcessors(), System.getProperty("java.version")));
        out.append("| Scenario | Cells | Towers | Sequential (median) | Parallel (median) | Speed-up |\n");
        out.append("|---|---:|---:|---:|---:|---:|\n");
        for (Measurement m : measurements) {
            out.append(String.format(Locale.ROOT, "| %s | %,d | %d | %.1f ms | %.1f ms | %.1f× |%n",
                    m.scenario().name(), m.cells(), m.towers(), m.sequentialMs(), m.parallelMs(), m.speedup()));
        }
        return out.toString();
    }
}
