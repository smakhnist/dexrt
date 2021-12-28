package com.aa.dexrt.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.socket.TextMessage;

public class RTServerUtil {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static TextMessage toTextMessage(Object object) {
        try {
            return new TextMessage(OBJECT_MAPPER.writeValueAsString(object));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(String.format("Unable to transform object of class %s into json string", object.getClass().getSimpleName()));
        }
    }
}
