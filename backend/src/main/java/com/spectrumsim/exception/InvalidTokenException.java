package com.spectrumsim.exception;

/**
 * A JWT is missing, malformed, wrongly signed, expired or of the wrong type.
 * The message is for logs; clients only ever see a generic 401.
 */
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException(String message) {
        super(message);
    }

    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
