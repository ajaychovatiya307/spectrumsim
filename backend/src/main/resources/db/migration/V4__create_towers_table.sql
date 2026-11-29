-- V4: towers placed inside a project. Deleting a project deletes its towers.
CREATE TABLE towers (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id         BIGINT           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    name               VARCHAR(100)     NOT NULL,
    latitude           DOUBLE PRECISION NOT NULL,
    longitude          DOUBLE PRECISION NOT NULL,
    type               VARCHAR(30)      NOT NULL,
    frequency_mhz      DOUBLE PRECISION NOT NULL,
    transmit_power_dbm DOUBLE PRECISION NOT NULL,
    range_km           DOUBLE PRECISION NOT NULL,
    -- Money: exact decimal, never floating point
    cost               NUMERIC(14, 2)   NOT NULL,
    version            BIGINT           NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ      NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ      NOT NULL DEFAULT now(),

    CONSTRAINT ck_towers_type CHECK (type IN ('FIVE_G_MMWAVE', 'FIVE_G_MIDBAND', 'FOUR_G_LTE')),
    CONSTRAINT ck_towers_position CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_towers_frequency CHECK (frequency_mhz > 0 AND frequency_mhz <= 100000),
    CONSTRAINT ck_towers_power CHECK (transmit_power_dbm BETWEEN -30 AND 80),
    CONSTRAINT ck_towers_range CHECK (range_km > 0 AND range_km <= 50),
    CONSTRAINT ck_towers_cost CHECK (cost >= 0)
);

-- Towers are always loaded per project
CREATE INDEX ix_towers_project_id ON towers (project_id);
