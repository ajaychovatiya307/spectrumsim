-- V3: planning projects. Each project belongs to one user and covers a rectangular area
-- (min/max latitude and longitude) in which towers are placed.
CREATE TABLE projects (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id    BIGINT           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name        VARCHAR(100)     NOT NULL,
    description VARCHAR(1000),
    min_lat     DOUBLE PRECISION NOT NULL,
    min_lng     DOUBLE PRECISION NOT NULL,
    max_lat     DOUBLE PRECISION NOT NULL,
    max_lng     DOUBLE PRECISION NOT NULL,
    -- Optimistic locking: incremented on every update so concurrent edits are detected
    version     BIGINT           NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ      NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ      NOT NULL DEFAULT now(),

    CONSTRAINT ck_projects_lat_range CHECK (min_lat BETWEEN -90 AND 90 AND max_lat BETWEEN -90 AND 90),
    CONSTRAINT ck_projects_lng_range CHECK (min_lng BETWEEN -180 AND 180 AND max_lng BETWEEN -180 AND 180),
    CONSTRAINT ck_projects_bounds_order CHECK (min_lat < max_lat AND min_lng < max_lng)
);

-- "My projects" is the most common query
CREATE INDEX ix_projects_owner_id ON projects (owner_id);
