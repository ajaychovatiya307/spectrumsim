package com.spectrumsim.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A rectangle inside a project where no tower may be placed (e.g. sea, lake, nature reserve, airport).
 * Maps to the {@code no_build_zones} table created by Flyway migration V5.
 */
@Entity
@Table(name = "no_build_zones")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoBuildZone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "min_lat", nullable = false)
    private double minLat;

    @Column(name = "min_lng", nullable = false)
    private double minLng;

    @Column(name = "max_lat", nullable = false)
    private double maxLat;

    @Column(name = "max_lng", nullable = false)
    private double maxLng;

    @Version
    @Column(nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public NoBuildZone(Project project, String name, double minLat, double minLng, double maxLat, double maxLng) {
        this.project = project;
        update(name, minLat, minLng, maxLat, maxLng);
    }

    public void update(String name, double minLat, double minLng, double maxLat, double maxLng) {
        this.name = name;
        this.minLat = minLat;
        this.minLng = minLng;
        this.maxLat = maxLat;
        this.maxLng = maxLng;
    }

    /** True when the point lies inside the zone (edges included: a tower exactly on the border is "inside"). */
    public boolean contains(double latitude, double longitude) {
        return latitude >= minLat && latitude <= maxLat && longitude >= minLng && longitude <= maxLng;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof NoBuildZone that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return NoBuildZone.class.hashCode();
    }

    @Override
    public String toString() {
        return "NoBuildZone{id=" + id + ", name='" + name + "'}";
    }
}
