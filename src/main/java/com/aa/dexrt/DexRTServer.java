package com.aa.dexrt;

import java.util.concurrent.Flow;

import com.aa.dexrt.component.RestCallerService;
import com.aa.dexrt.repository.InstrumentRepository;
import com.aa.dexrt.service.DexPriceCallerService;
import com.aa.dexrt.service.HealthMonitor;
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
    private InstrumentRepository instrumentRepository;

    @Autowired
    private RTFeedPublisher rtFeedPublisher;

    @Autowired
    private HealthMonitor healthMonitor;

    @Bean
    RTServerWebSocketHandler handler(){
        return new RTServerWebSocketHandler(rtFeedPublisher, instrumentRepository, healthMonitor);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler(), RT_API_URI);
    }

    public static void main(String[] args) {
        SpringApplication.run(DexRTServer.class);
    }
}