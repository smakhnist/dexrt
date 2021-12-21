package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class SystemTaskMessage implements RTMessage {
    public static final String SYSTEM_MESSAGE_TYPE = "system";

    @JsonProperty("messageType")
    private final String messageType = SYSTEM_MESSAGE_TYPE;

    private final String message;

    public SystemTaskMessage(String message) {
        this.message = message;
    }
}