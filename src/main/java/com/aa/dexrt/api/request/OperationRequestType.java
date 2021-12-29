package com.aa.dexrt.api.request;

public enum OperationRequestType {
    SUBSCRIBE_ASK,
    SUBSCRIBE_BID,
    SUBSCRIBE_BID_ASK,

    PING(true);

    private final boolean isSystem;

    OperationRequestType() {
        this(false);
    }

    OperationRequestType(boolean isSystem) {
        this.isSystem = isSystem;
    }

    public static OperationRequestType fromString(String operationAsString) {
        for (OperationRequestType operationRequestType : values()) {
            if (operationRequestType.name().equalsIgnoreCase(operationAsString) ||
                    operationRequestType.name().replace("_", "").equalsIgnoreCase(operationAsString)) {
                return operationRequestType;
            }
        }
        throw new IllegalArgumentException(String.format("Undefined operation %s", operationAsString));
    }

    public boolean isSystem() {
        return isSystem;
    }
}
