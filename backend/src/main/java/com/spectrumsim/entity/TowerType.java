package com.spectrumsim.entity;

import java.math.BigDecimal;

/**
 * Kinds of tower with typical default values. A planner can override every value per tower.
 * <ul>
 *   <li>Higher frequency carries more data but travels a shorter distance, so mmWave cells are small.</li>
 *   <li>Transmit power is in dBm (decibel-milliwatts): 30 dBm = 1 W, 43 dBm ≈ 20 W, 46 dBm ≈ 40 W.</li>
 *   <li>Antenna gain (dBi) is how strongly the antenna focuses energy towards users: ~17 dBi for macro
 *       sector panels, ~30 dBi for mmWave beam-forming arrays. It is a property of the type, not of each tower.</li>
 *   <li>Cost is an indicative total installed cost in Indian rupees (equipment, mast, installation).</li>
 * </ul>
 */
public enum TowerType {

    /** 28 GHz small cell: very high capacity, short range (street-level hotspots). */
    FIVE_G_MMWAVE("5G mmWave", 28_000, 30.0, 0.5, new BigDecimal("1500000"), 30.0),

    /** 3.5 GHz (n78) macro cell: the main 5G layer in India; balance of capacity and range. */
    FIVE_G_MIDBAND("5G Mid-band", 3_500, 43.0, 2.0, new BigDecimal("3500000"), 17.0),

    /** 1800 MHz (band 3) macro cell: long range, lower capacity; wide-area coverage. */
    FOUR_G_LTE("4G LTE", 1_800, 46.0, 5.0, new BigDecimal("2500000"), 17.0);

    private final String label;
    private final double defaultFrequencyMHz;
    private final double defaultTransmitPowerDbm;
    private final double defaultRangeKm;
    private final BigDecimal defaultCost;
    private final double antennaGainDbi;

    TowerType(String label, double defaultFrequencyMHz, double defaultTransmitPowerDbm, double defaultRangeKm,
              BigDecimal defaultCost, double antennaGainDbi) {
        this.label = label;
        this.defaultFrequencyMHz = defaultFrequencyMHz;
        this.defaultTransmitPowerDbm = defaultTransmitPowerDbm;
        this.defaultRangeKm = defaultRangeKm;
        this.defaultCost = defaultCost;
        this.antennaGainDbi = antennaGainDbi;
    }

    public String label() {
        return label;
    }

    public double defaultFrequencyMHz() {
        return defaultFrequencyMHz;
    }

    public double defaultTransmitPowerDbm() {
        return defaultTransmitPowerDbm;
    }

    public double defaultRangeKm() {
        return defaultRangeKm;
    }

    public BigDecimal defaultCost() {
        return defaultCost;
    }

    public double antennaGainDbi() {
        return antennaGainDbi;
    }
}
