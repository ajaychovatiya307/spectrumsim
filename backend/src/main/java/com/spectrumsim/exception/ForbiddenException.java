package com.spectrumsim.exception;

/** The resource exists but belongs to someone else. Mapped to 403 Forbidden. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
