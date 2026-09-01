package com.cronos.exception;

public class CronosException extends RuntimeException {

    public CronosException(String message) {
        super(message);
    }

    public CronosException(String message, Throwable cause) {
        super(message, cause);
    }
}
