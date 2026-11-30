package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The same worked examples as docs/coverage-concepts.md. */
class SignalUtilsTest {

    private static final double TOLERANCE = 0.01;

    @Test
    void oneKilometreAtOneMegahertzIsJustTheConstant() {
        assertThat(SignalUtils.fsplDb(1, 1)).isCloseTo(32.44, within(1e-9));
    }

    @ParameterizedTest(name = "{0} km at {1} MHz → {2} dB")
    @CsvSource({
            "0.5, 3500, 97.30",
            "1,   3500, 103.32",
            "2,   3500, 109.34",
            "4,   3500, 115.36",
            "1,   1800, 97.55",
            "1,   28000, 121.38",
    })
    void knownPathLossValues(double distanceKm, double frequencyMHz, double expectedDb) {
        assertThat(SignalUtils.fsplDb(distanceKm, frequencyMHz)).isCloseTo(expectedDb, within(TOLERANCE));
    }

    @Test
    void doublingTheDistanceAddsAbout6Db() {
        double difference = SignalUtils.fsplDb(2, 3500) - SignalUtils.fsplDb(1, 3500);
        assertThat(difference).isCloseTo(6.02, within(TOLERANCE));
    }

    @Test
    void tenTimesTheFrequencyAdds20Db() {
        double difference = SignalUtils.fsplDb(1, 35_000) - SignalUtils.fsplDb(1, 3_500);
        assertThat(difference).isCloseTo(20.0, within(1e-9));
    }

    @Test
    void midBandTowerAtTwoKilometres() {
        // 43 dBm + 17 dBi − 109.34 dB − 40 dB
        assertThat(SignalUtils.receivedPowerDbm(43, 17, 40, 2, 3500)).isCloseTo(-89.34, within(TOLERANCE));
    }

    @Test
    void halvingTheDistanceGives6DbMoreSignal() {
        double atOneKm = SignalUtils.receivedPowerDbm(43, 17, 40, 1, 3500);
        double atTwoKm = SignalUtils.receivedPowerDbm(43, 17, 40, 2, 3500);
        assertThat(atOneKm - atTwoKm).isCloseTo(6.02, within(TOLERANCE));
    }

    @Test
    void distanceZeroIsTreatedAsOneMetreInsteadOfInfinity() {
        double loss = SignalUtils.fsplDb(0, 3500);
        assertThat(Double.isFinite(loss)).isTrue();
        assertThat(loss).isEqualTo(SignalUtils.fsplDb(0.001, 3500));
    }

    @Test
    void invalidInputsAreRejected() {
        assertThatThrownBy(() -> SignalUtils.fsplDb(-1, 3500)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignalUtils.fsplDb(1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignalUtils.fsplDb(Double.NaN, 3500)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dbmToMilliwatts() {
        assertThat(SignalUtils.dbmToMilliwatts(0)).isCloseTo(1.0, within(1e-12));
        assertThat(SignalUtils.dbmToMilliwatts(30)).isCloseTo(1000.0, within(1e-9));
        assertThat(SignalUtils.dbmToMilliwatts(43)).isCloseTo(19_952.6, within(0.1)); // ≈ 20 W
    }
}
