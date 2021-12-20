package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class SystemTaskMessage implements DexrtMessage {
    @JsonProperty("messageType")
    private final String messageType = "system";

    private final String message;

    public SystemTaskMessage(String message) {
        this.message = message;
    }
}