package com.spectrumsim.service.coverage;

/**
 * Radio signal calculations in decibels. See docs/coverage-concepts.md, sections 1, 3 and 4.
 */
public final class SignalUtils {

    /** Constant of the FSPL formula when distance is in km and frequency in MHz. */
    static final double FSPL_CONSTANT_KM_MHZ = 32.44;

    /**
     * Distances below 1 m are treated as 1 m. FSPL uses log10(distance), which goes to minus infinity at 0,
     * and a phone standing right under the mast does not get infinite signal either.
     */
    static final double MIN_DISTANCE_KM = 0.001;

    private SignalUtils() {
    }

    /**
     * Free Space Path Loss: how much the signal weakens over open space.
     * <pre>FSPL(dB) = 20·log10(d_km) + 20·log10(f_MHz) + 32.44</pre>
     * Double the distance → +6 dB; ten times the frequency → +20 dB.
     */
    public static double fsplDb(double distanceKm, double frequencyMHz) {
        if (distanceKm < 0 || Double.isNaN(distanceKm)) {
            throw new IllegalArgumentException("distanceKm must be >= 0, was " + distanceKm);
        }
        if (frequencyMHz <= 0 || Double.isNaN(frequencyMHz)) {
            throw new IllegalArgumentException("frequencyMHz must be > 0, was " + frequencyMHz);
        }
        double distance = Math.max(distanceKm, MIN_DISTANCE_KM);
        return 20 * Math.log10(distance) + 20 * Math.log10(frequencyMHz) + FSPL_CONSTANT_KM_MHZ;
    }

    /**
     * Signal power arriving at a point.
     * <pre>received = transmit power + antenna gain − FSPL − environment loss</pre>
     *
     * @param transmitPowerDbm  tower output power, dBm
     * @param antennaGainDbi    how much the tower antenna focuses energy, dBi
     * @param environmentLossDb allowance for walls, trees, cables etc. that FSPL ignores, dB
     * @param distanceKm        distance from the tower, km
     * @param frequencyMHz      carrier frequency, MHz
     * @return received power in dBm (more negative = weaker)
     */
    public static double receivedPowerDbm(double transmitPowerDbm, double antennaGainDbi, double environmentLossDb,
                                          double distanceKm, double frequencyMHz) {
        return transmitPowerDbm + antennaGainDbi - fsplDb(distanceKm, frequencyMHz) - environmentLossDb;
    }

    /** Converts dBm to milliwatts (for explanations; the engine works in dBm). */
    public static double dbmToMilliwatts(double dbm) {
        return Math.pow(10, dbm / 10);
    }
}
