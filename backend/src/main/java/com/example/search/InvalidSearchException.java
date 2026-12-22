package com.example.search;

/** Raised for any search parameter that breaks the contract; mapped to HTTP 400. */
public class InvalidSearchException extends RuntimeException {
    public InvalidSearchException(String message) {
        super(message);
    }
}
