package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RTErrorResponseVO {
    @JsonProperty(value = "type")
    private String serverResponseType = "error";

    @JsonProperty(value = "message")
    private String errorMessage;

    public RTErrorResponseVO(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
