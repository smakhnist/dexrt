package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class RTErrorMessage implements RTMessage {
    public static final String ERROR_MESSAGE_TYPE = "error";

    @JsonProperty("messageType")
    private final String messageType = ERROR_MESSAGE_TYPE;

    @JsonProperty(value = "message")
    private final String errorMessage;

    public RTErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
