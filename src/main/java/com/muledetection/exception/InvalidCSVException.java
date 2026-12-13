package com.muledetection.exception;

// Use this when the upload cannot go ahead. Individual bad rows can still go in a validation report
// when there are other rows worth analyzing.
public class InvalidCSVException extends RuntimeException {
    public InvalidCSVException(String message) {
        super(message);
    }
    public InvalidCSVException(String message, Throwable cause) {
        super(message, cause);
    }
}
