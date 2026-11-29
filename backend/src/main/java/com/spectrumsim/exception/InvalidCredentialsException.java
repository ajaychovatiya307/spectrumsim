package com.spectrumsim.exception;

/**
 * Wrong email or password at login. Mapped to 401.
 * The message is the same in both cases, so attackers cannot find out which emails are registered.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
