package com.aa.dexrt;

import com.aa.dexrt.service.InstrumentService;
import com.aa.dexrt.service.RTFeedPublisher;
import com.aa.dexrt.service.RTServerWebSocketHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@SpringBootApplication
@EnableWebSocket
public class DexRTServer implements WebSocketConfigurer {
    public static final String RT_API_URI = "/realtime/v1";

    @Autowired
    private RTFeedPublisher rtFeedPublisher;
    @Bean
    RTServerWebSocketHandler handler() {
        return new RTServerWebSocketHandler(rtFeedPublisher);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler(), RT_API_URI);
    }

    public static void main(String[] args) {
        try {
            SpringApplication.run(DexRTServer.class);
        }catch (Exception e) {
            e.printStackTrace();
        }
    }
}