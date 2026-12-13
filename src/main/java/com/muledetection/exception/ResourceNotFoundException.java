package com.muledetection.exception;

// A saved link can point to an account or upload we cannot find. We return a missing-record error
// rather than making up an empty account with a score of zero.
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
