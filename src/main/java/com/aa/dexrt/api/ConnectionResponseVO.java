package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class ConnectionResponseVO implements DexrtMessage {
    public static final String RT_SERVER_VERSION_TMP_CONSTANT = "1.0";

    @JsonProperty("messageType")
    private final String messageType = "welcome";

    @JsonProperty("info")
    private final String welcomeInfo;

    @JsonProperty("version")
    private final String version;

    public ConnectionResponseVO() {
        this.welcomeInfo = "Welcome to the Dex Realtime API";
        this.version = RT_SERVER_VERSION_TMP_CONSTANT;
    }
}
