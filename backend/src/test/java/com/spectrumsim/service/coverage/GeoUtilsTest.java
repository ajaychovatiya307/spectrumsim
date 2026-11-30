package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** Known distances, checked against independent references (great-circle calculators). */
class GeoUtilsTest {

    @Test
    void trivandrumToKochi() {
        assertThat(GeoUtils.haversineKm(8.5241, 76.9366, 9.9312, 76.2673)).isCloseTo(172.85, within(0.05));
    }

    @Test
    void londonToParis() {
        assertThat(GeoUtils.haversineKm(51.5074, -0.1278, 48.8566, 2.3522)).isCloseTo(343.56, within(0.5));
    }

    @Test
    void twoTowersInTheCity() {
        assertThat(GeoUtils.haversineKm(8.523, 76.940, 8.483, 76.948)).isCloseTo(4.534, within(0.005));
    }

    @Test
    void samePointIsZero() {
        assertThat(GeoUtils.haversineKm(8.5, 76.9, 8.5, 76.9)).isZero();
    }

    @Test
    void distanceIsSymmetric() {
        assertThat(GeoUtils.haversineKm(8.5, 76.9, 9.1, 77.3))
                .isCloseTo(GeoUtils.haversineKm(9.1, 77.3, 8.5, 76.9), within(1e-12));
    }

    @Test
    void oneDegreeOfLatitudeIsAbout111Km() {
        assertThat(GeoUtils.haversineKm(10, 50, 11, 50)).isCloseTo(GeoUtils.KM_PER_DEGREE_LAT, within(1e-6));
        assertThat(GeoUtils.KM_PER_DEGREE_LAT).isCloseTo(111.195, within(0.001));
    }

    @Test
    void longitudeDegreesShrinkTowardsThePoles() {
        assertThat(GeoUtils.kmPerDegreeLng(0)).isCloseTo(111.195, within(0.001));
        assertThat(GeoUtils.kmPerDegreeLng(60)).isCloseTo(55.6, within(0.01)); // cos 60° = 0.5
        assertThat(GeoUtils.kmPerDegreeLng(90)).isCloseTo(0, within(1e-9));
    }

    @Test
    void oppositeSidesOfTheEarthAreHalfTheCircumference() {
        assertThat(GeoUtils.haversineKm(0, 0, 0, 180)).isCloseTo(Math.PI * GeoUtils.EARTH_RADIUS_KM, within(1e-6));
    }

    @Test
    void convertsKilometresToDegrees() {
        assertThat(GeoUtils.kmToLatDegrees(GeoUtils.KM_PER_DEGREE_LAT)).isCloseTo(1.0, within(1e-12));
        assertThat(GeoUtils.kmToLngDegrees(55.6, 60)).isCloseTo(1.0, within(0.001));
        assertThat(GeoUtils.kmToLngDegrees(1, 90)).isEqualTo(360.0);
    }
}
