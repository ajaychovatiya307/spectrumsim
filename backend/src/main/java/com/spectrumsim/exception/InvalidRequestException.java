package com.spectrumsim.exception;

/**
 * The request is well-formed but breaks a business rule (e.g. tower outside the project area, unknown
 * sort field). Mapped to 400 Bad Request.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
