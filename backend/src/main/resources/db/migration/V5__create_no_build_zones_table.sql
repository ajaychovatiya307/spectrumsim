-- V5: no-build zones. Rectangles inside a project where towers must not be placed (sea, lakes, reserves,
-- airports, ...). Deleting a project deletes its zones.
CREATE TABLE no_build_zones (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id  BIGINT           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    name        VARCHAR(100)     NOT NULL,
    min_lat     DOUBLE PRECISION NOT NULL,
    min_lng     DOUBLE PRECISION NOT NULL,
    max_lat     DOUBLE PRECISION NOT NULL,
    max_lng     DOUBLE PRECISION NOT NULL,
    version     BIGINT           NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ      NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ      NOT NULL DEFAULT now(),

    CONSTRAINT ck_no_build_zones_lat_range CHECK (min_lat BETWEEN -90 AND 90 AND max_lat BETWEEN -90 AND 90),
    CONSTRAINT ck_no_build_zones_lng_range CHECK (min_lng BETWEEN -180 AND 180 AND max_lng BETWEEN -180 AND 180),
    CONSTRAINT ck_no_build_zones_bounds_order CHECK (min_lat < max_lat AND min_lng < max_lng)
);

CREATE INDEX ix_no_build_zones_project_id ON no_build_zones (project_id);
