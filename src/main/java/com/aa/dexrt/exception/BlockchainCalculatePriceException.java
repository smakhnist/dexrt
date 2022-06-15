package com.aa.dexrt.exception;

public class BlockchainCalculatePriceException extends RuntimeException{
    public BlockchainCalculatePriceException(String message) {
        super(message);
    }

    public BlockchainCalculatePriceException(String message, Throwable cause) {
        super(message, cause);
    }
}
