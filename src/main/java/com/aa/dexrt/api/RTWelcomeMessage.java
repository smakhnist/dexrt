package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString
public class RTWelcomeMessage implements RTMessage {
    private String messageType;

    @JsonProperty("info")
    private String welcomeInfo;

    @JsonProperty("version")
    private String version;
}
