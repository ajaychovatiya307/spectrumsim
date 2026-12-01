package com.spectrumsim.service.coverage;

import com.spectrumsim.service.coverage.CoverageModel.Area;
import com.spectrumsim.service.coverage.CoverageModel.Cell;
import com.spectrumsim.service.coverage.CoverageModel.Result;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Finds connected dead zones in a coverage grid with breadth-first search (BFS). See docs/auto-suggest.md.
 * <p>
 * Two NONE cells belong to the same zone when you can walk from one to the other through NONE cells, moving
 * up, down, left or right (4-neighbour connectivity; touching only at a corner does not count).
 * Stateless and thread-safe.
 */
@Service
public class DeadZoneDetector {

    /**
     * A connected area without coverage.
     *
     * @param cellCount       number of grid cells in the zone
     * @param areaKm2         approximate area (cells × area of one cell)
     * @param centerLatitude  centre: the zone's cell closest to its centroid, so always inside the zone
     * @param centerLongitude see centerLatitude
     * @param minLat          bounding box of the zone's cell centres
     * @param minLng          see minLat
     * @param maxLat          see minLat
     * @param maxLng          see minLat
     * @param cells           the zone's cells, in the order BFS found them
     */
    public record DeadZone(int cellCount, double areaKm2, double centerLatitude, double centerLongitude,
                           double minLat, double minLng, double maxLat, double maxLng, List<Cell> cells) {
    }

    /** The largest dead zone, or empty if every cell is covered. Ties go to the zone found first. */
    public Optional<DeadZone> findLargest(Result result, Area area) {
        return findLargest(result, area, new boolean[result.cells().size()]);
    }

    /** Like {@link #findLargest(Result, Area)}, ignoring cells marked as excluded (inside no-build zones). */
    public Optional<DeadZone> findLargest(Result result, Area area, boolean[] excluded) {
        return findAll(result, area, excluded).stream().findFirst();
    }

    /** All dead zones, largest first; zones of equal size keep the order in which the grid scan met them. */
    public List<DeadZone> findAll(Result result, Area area) {
        return findAll(result, area, new boolean[result.cells().size()]);
    }

    /**
     * Like {@link #findAll(Result, Area)}, but cells marked in {@code excluded} (e.g. inside no-build zones) never
     * count as dead: they do not form zones and they split zones like covered cells do.
     */
    public List<DeadZone> findAll(Result result, Area area, boolean[] excluded) {
        int rows = result.rows();
        int columns = result.columns();
        List<Cell> cells = result.cells();
        double cellAreaKm2 = areaKm2(area) / cells.size();

        // Excluded cells start as "visited", so BFS never enters or starts from them
        boolean[] visited = excluded.clone();
        // Plain int array as the queue: each cell enters it at most once, so its size is the cell count
        int[] queue = new int[cells.size()];
        List<DeadZone> zones = new ArrayList<>();

        for (int start = 0; start < cells.size(); start++) {
            if (visited[start] || !isDead(cells.get(start))) {
                continue;
            }
            // BFS from this cell: head = next cell to process, tail = where the next found cell goes
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            visited[start] = true;
            while (head < tail) {
                int index = queue[head++];
                int row = index / columns;
                int column = index % columns;
                // Up, down, left, right, each only if it stays inside the grid
                if (row > 0) {
                    tail = visit(index - columns, cells, visited, queue, tail);
                }
                if (row < rows - 1) {
                    tail = visit(index + columns, cells, visited, queue, tail);
                }
                if (column > 0) {
                    tail = visit(index - 1, cells, visited, queue, tail);
                }
                if (column < columns - 1) {
                    tail = visit(index + 1, cells, visited, queue, tail);
                }
            }
            zones.add(toZone(queue, tail, cells, cellAreaKm2));
        }
        // Stable sort: equal sizes keep their discovery order, so the result is deterministic
        zones.sort(Comparator.comparingInt(DeadZone::cellCount).reversed());
        return zones;
    }

    /** Queues a neighbour if it is dead and not seen before. Returns the new queue end. */
    private static int visit(int neighbour, List<Cell> cells, boolean[] visited, int[] queue, int tail) {
        if (!visited[neighbour] && isDead(cells.get(neighbour))) {
            visited[neighbour] = true;
            queue[tail++] = neighbour;
        }
        return tail;
    }

    private static boolean isDead(Cell cell) {
        return cell.level() == CoverageLevel.NONE;
    }

    private static DeadZone toZone(int[] queue, int size, List<Cell> cells, double cellAreaKm2) {
        List<Cell> zoneCells = new ArrayList<>(size);
        double sumLat = 0;
        double sumLng = 0;
        double minLat = Double.POSITIVE_INFINITY;
        double minLng = Double.POSITIVE_INFINITY;
        double maxLat = Double.NEGATIVE_INFINITY;
        double maxLng = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < size; i++) {
            Cell cell = cells.get(queue[i]);
            zoneCells.add(cell);
            sumLat += cell.latitude();
            sumLng += cell.longitude();
            minLat = Math.min(minLat, cell.latitude());
            minLng = Math.min(minLng, cell.longitude());
            maxLat = Math.max(maxLat, cell.latitude());
            maxLng = Math.max(maxLng, cell.longitude());
        }
        double centroidLat = sumLat / size;
        double centroidLng = sumLng / size;

        // The centroid of a C-shaped zone can lie outside it (in the covered part), so use the zone's own cell
        // that is closest to the centroid: still "in the middle" for compact zones, always inside the zone
        Cell center = zoneCells.getFirst();
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Cell cell : zoneCells) {
            double distance = GeoUtils.haversineKm(cell.latitude(), cell.longitude(), centroidLat, centroidLng);
            if (distance < bestDistance) {
                bestDistance = distance;
                center = cell;
            }
        }
        return new DeadZone(size, size * cellAreaKm2, center.latitude(), center.longitude(),
                minLat, minLng, maxLat, maxLng, List.copyOf(zoneCells));
    }

    private static double areaKm2(Area area) {
        double midLat = (area.minLat() + area.maxLat()) / 2;
        return (area.maxLat() - area.minLat()) * GeoUtils.KM_PER_DEGREE_LAT
                * (area.maxLng() - area.minLng()) * GeoUtils.kmPerDegreeLng(midLat);
    }
}
