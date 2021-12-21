package com.aa.dexrt.api;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Getter
@NoArgsConstructor
@ToString
public class RTSystemTaskMessage implements RTMessage {
    private String messageType;

    private String message;

    public RTSystemTaskMessage(String message) {
        this.message = message;
    }
}