package com.krasimirkolchev.userservice.exception;

public class UserCreationException extends RuntimeException {
    public UserCreationException(String msg, Exception cause) {
        super(msg, cause);
    }
}
