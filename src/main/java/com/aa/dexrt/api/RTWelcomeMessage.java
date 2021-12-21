package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class RTWelcomeMessage implements RTMessage {
    public static final String RT_SERVER_VERSION_TMP_CONSTANT = "1.0";
    public static final String WELCOME_MESSAGE_TYPE = "welcome";

    @JsonProperty("messageType")
    private final String messageType = WELCOME_MESSAGE_TYPE;

    @JsonProperty("info")
    private final String welcomeInfo;

    @JsonProperty("version")
    private final String version;

    public RTWelcomeMessage() {
        this.welcomeInfo = "Welcome to the Dex Realtime API";
        this.version = RT_SERVER_VERSION_TMP_CONSTANT;
    }
}
