package com.spectrumsim.exception;

/**
 * Thrown when a requested resource (project, tower, ...) does not exist.
 * The global exception handler turns it into a 404 response.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    /** Convenience factory, e.g. {@code ResourceNotFoundException.of("Project", 42)} → "Project 42 not found". */
    public static ResourceNotFoundException of(String resourceName, Object id) {
        return new ResourceNotFoundException(resourceName + " " + id + " not found");
    }
}
