package com.aa.dexrt.service.exception;

public class BlockchainDataRetrievalException extends RuntimeException {
    public BlockchainDataRetrievalException(String message) {
        super(message);
    }

    public BlockchainDataRetrievalException(String message, Throwable cause) {
        super(message, cause);
    }
}
