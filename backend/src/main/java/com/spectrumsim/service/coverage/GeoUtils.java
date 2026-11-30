package com.spectrumsim.service.coverage;

/**
 * Distances on the Earth's surface. See docs/coverage-concepts.md, section 2.
 */
public final class GeoUtils {

    /** Mean Earth radius (IUGG), in km. */
    public static final double EARTH_RADIUS_KM = 6371.0088;

    /** Length of one degree of latitude, in km (the same everywhere on Earth). */
    public static final double KM_PER_DEGREE_LAT = Math.PI * EARTH_RADIUS_KM / 180.0;

    private GeoUtils() {
    }

    /**
     * Great-circle distance between two points with the Haversine formula.
     * <pre>
     * a = sin²(Δlat/2) + cos(lat1)·cos(lat2)·sin²(Δlng/2)
     * d = 2·R·asin(√a)
     * </pre>
     *
     * @return distance in km
     */
    public static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double deltaPhi = Math.toRadians(lat2 - lat1);
        double deltaLambda = Math.toRadians(lng2 - lng1);

        double sinHalfDeltaPhi = Math.sin(deltaPhi / 2);
        double sinHalfDeltaLambda = Math.sin(deltaLambda / 2);
        double a = sinHalfDeltaPhi * sinHalfDeltaPhi
                + Math.cos(phi1) * Math.cos(phi2) * sinHalfDeltaLambda * sinHalfDeltaLambda;
        // min(1, a) guards against tiny floating-point overshoot for antipodal points
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.min(1.0, a)));
    }

    /** Length of one degree of longitude at the given latitude, in km (shrinks towards the poles). */
    public static double kmPerDegreeLng(double latitude) {
        return KM_PER_DEGREE_LAT * Math.cos(Math.toRadians(latitude));
    }

    /** How many degrees of latitude a distance spans. */
    public static double kmToLatDegrees(double km) {
        return km / KM_PER_DEGREE_LAT;
    }

    /**
     * How many degrees of longitude a distance spans at the given latitude.
     * Near the poles one degree becomes tiny, so the result is capped at 360°.
     */
    public static double kmToLngDegrees(double km, double latitude) {
        double kmPerDegree = kmPerDegreeLng(latitude);
        return kmPerDegree <= 1e-9 ? 360.0 : Math.min(360.0, km / kmPerDegree);
    }
}
