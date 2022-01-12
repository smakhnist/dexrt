package com.aa.dexrt.exception;

public class NoDexPriceException extends RuntimeException {
    public NoDexPriceException(String message) {
        super(message);
    }

    public NoDexPriceException(String message, Throwable cause) {
        super(message, cause);
    }
}
