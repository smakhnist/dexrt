package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class RTErrorResponseVO implements DexrtMessage {

    @JsonProperty("messageType")
    private final String messageType = "error";

    @JsonProperty(value = "message")
    private final String errorMessage;

    public RTErrorResponseVO(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
