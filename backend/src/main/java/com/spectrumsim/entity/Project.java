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
 * A planning project: a named rectangular area (bounding box) owned by one user.
 * Maps to the {@code projects} table created by Flyway migration V3.
 */
@Entity
@Table(name = "projects")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY: loading a project does not load its owner unless needed
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(name = "min_lat", nullable = false)
    private double minLat;

    @Column(name = "min_lng", nullable = false)
    private double minLng;

    @Column(name = "max_lat", nullable = false)
    private double maxLat;

    @Column(name = "max_lng", nullable = false)
    private double maxLng;

    /** Hibernate increments this on every update and fails if someone else updated the row first. */
    @Version
    @Column(nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Project(User owner, String name, String description,
                   double minLat, double minLng, double maxLat, double maxLng) {
        this.owner = owner;
        update(name, description, minLat, minLng, maxLat, maxLng);
    }

    public void update(String name, String description,
                       double minLat, double minLng, double maxLat, double maxLng) {
        this.name = name;
        this.description = description;
        this.minLat = minLat;
        this.minLng = minLng;
        this.maxLat = maxLat;
        this.maxLng = maxLng;
    }

    /** True when the point lies inside this project's area (edges included). */
    public boolean contains(double latitude, double longitude) {
        return latitude >= minLat && latitude <= maxLat && longitude >= minLng && longitude <= maxLng;
    }

    /** True when the given user owns this project. Compares ids, so the lazy owner is not loaded. */
    public boolean isOwnedBy(Long userId) {
        return owner.getId().equals(userId);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Project that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Project.class.hashCode();
    }

    @Override
    public String toString() {
        return "Project{id=" + id + ", name='" + name + "'}";
    }
}
