package com.muledetection.exception;

// This gives transaction errors their own type so the API can report a bad input separately from a server failure.
public class InvalidTransactionException extends RuntimeException {
    public InvalidTransactionException(String message) {
        super(message);
    }
}
