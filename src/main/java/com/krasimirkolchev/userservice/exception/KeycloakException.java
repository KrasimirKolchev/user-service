package com.krasimirkolchev.userservice.exception;

public class KeycloakException extends RuntimeException {
    public KeycloakException(String msg) {
        super(msg);
    }

    public KeycloakException(String msg, Throwable cause) {
        super(msg, cause);
    }
}
