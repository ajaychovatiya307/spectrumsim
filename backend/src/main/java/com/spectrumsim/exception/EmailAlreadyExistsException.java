package com.spectrumsim.exception;

/** Registration with an email that already has an account. Mapped to 409 Conflict. */
public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException() {
        super("An account with this email already exists");
    }
}
