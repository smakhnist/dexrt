package com.aa.dexrt.exception;

public class BlockchainPriceServiceException extends RuntimeException {
    public BlockchainPriceServiceException(String message) {
        super(message);
    }

    public BlockchainPriceServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
