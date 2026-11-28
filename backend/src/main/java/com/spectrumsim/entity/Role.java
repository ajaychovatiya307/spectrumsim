package com.spectrumsim.entity;

/** What a user is allowed to do. Stored as text in {@code users.role}. */
public enum Role {
    /** Regular planner: manages their own projects and towers. */
    USER,
    /** Administrator: extra management rights. */
    ADMIN
}
