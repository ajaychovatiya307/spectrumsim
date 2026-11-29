package com.spectrumsim.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** A tower placed inside a project. Maps to the {@code towers} table created by Flyway migration V4. */
@Entity
@Table(name = "towers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tower {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TowerType type;

    @Column(name = "frequency_mhz", nullable = false)
    private double frequencyMHz;

    @Column(name = "transmit_power_dbm", nullable = false)
    private double transmitPowerDbm;

    @Column(name = "range_km", nullable = false)
    private double rangeKm;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal cost;

    @Version
    @Column(nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Tower(Project project, TowerSpec spec) {
        this.project = project;
        apply(spec);
    }

    public void apply(TowerSpec spec) {
        this.name = spec.name();
        this.latitude = spec.latitude();
        this.longitude = spec.longitude();
        this.type = spec.type();
        this.frequencyMHz = spec.frequencyMHz();
        this.transmitPowerDbm = spec.transmitPowerDbm();
        this.rangeKm = spec.rangeKm();
        this.cost = spec.cost();
    }

    /** All values of a tower except its identity, with defaults already resolved. */
    public record TowerSpec(String name, double latitude, double longitude, TowerType type,
                            double frequencyMHz, double transmitPowerDbm, double rangeKm, BigDecimal cost) {
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Tower that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Tower.class.hashCode();
    }

    @Override
    public String toString() {
        return "Tower{id=" + id + ", name='" + name + "', type=" + type + "}";
    }
}
