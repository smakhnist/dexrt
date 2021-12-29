package com.aa.dexrt.client.example;

import java.util.Objects;
import java.util.concurrent.CountDownLatch;

import com.aa.dexrt.api.RTMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Slf4j
public class SimpleClientWebSocketHandler extends TextWebSocketHandler {
    public static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private final CountDownLatch latch;

    public SimpleClientWebSocketHandler(CountDownLatch latch) {
        this.latch = latch;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("Connection established. SessionId: {}: ", session.getId());
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        try {
            RTMessage rtMessage = OBJECT_MAPPER.readValue(payload, RTMessage.class);
//            log.info(payload);
            log.info(Objects.toString(rtMessage));
        } catch (Exception e) {
            log.error("", e);
        }
        finally {
            this.latch.countDown();
        }
    }
}