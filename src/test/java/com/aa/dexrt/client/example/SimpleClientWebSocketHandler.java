package com.aa.dexrt.client.example;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Slf4j
public class SimpleClientWebSocketHandler extends TextWebSocketHandler {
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
        log.info("Received: " + message.getPayload() + " (" + this.latch.getCount() + ")");
        this.latch.countDown();
    }

}