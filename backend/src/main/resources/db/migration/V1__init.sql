-- V1: baseline migration.
-- Creates no tables yet; it gives Flyway a starting version so every
-- later schema change (V2, V3, ...) is applied in order on every database.
-- Real tables arrive with their features (users, projects, towers, ...).
SELECT 1;
