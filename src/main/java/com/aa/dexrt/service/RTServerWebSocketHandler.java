package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.aa.dexrt.api.RTErrorMessage;
import com.aa.dexrt.api.RTSystemTaskMessage;
import com.aa.dexrt.api.RTWelcomeMessage;
import com.aa.dexrt.api.request.DexrtRequest;
import com.aa.dexrt.api.request.InstrumentRequest;
import com.aa.dexrt.api.request.OperationRequestType;
import com.aa.dexrt.api.request.StrategyType;
import com.aa.dexrt.domain.ClientSubscription;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.util.RTServerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTServerWebSocketHandler extends TextWebSocketHandler {
    private final RTFeedPublisher publisher;

    private final ExecutorService systemRequestsHandler = Executors.newSingleThreadExecutor();

    private final ClientSessionDisconnectMonitor clientSessionDisconnectMonitor = new ClientSessionDisconnectMonitor();

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) {
        DexrtRequest requestVO = getRequest(session, message);
        if (requestVO == null) {
            return;
        }

        OperationRequestType operationRequestType;
        try {
            operationRequestType = OperationRequestType.fromString(requestVO.getOperation());
        } catch (Exception e) {
            responseWithError(session, e.getMessage());
            return;
        }

        try {
            if (!operationRequestType.isSystem()) {
                handleSubscribeOperation(session, requestVO);
            } else {
                systemRequestsHandler.execute(new SystemTask(requestVO, operationRequestType, session));
            }
        } catch (Exception e) {
            log.warn("Unable process client's request: {}\n\terror: {}", message.getPayload(), e.getMessage());
            responseWithError(session, e.getMessage());
        }
    }

    private void handleSubscribeOperation(WebSocketSession session, DexrtRequest requestVO) {
        Map<InstrumentKey, Set<Double>> map = new HashMap<>();
        for (InstrumentRequest instrumentRequest : requestVO.getInstruments()){
            InstrumentKey instrumentKey = new InstrumentKey(instrumentRequest.getPair(), DexInfo.valueOf(instrumentRequest.getDex()));
            map.put(instrumentKey, new HashSet<>(instrumentRequest.getAmounts()));
        }

        ClientSubscription clientSubscription = ClientSubscription.builder().clientRequestId(requestVO.getClientId())
                .amounts(map)
                .session(session)
                .strategyType(StrategyType.valueOf(requestVO.getStrategyType().toUpperCase()))
                .build();

        publisher.addSession(clientSubscription);
    }

    @Override
    public void handlePongMessage(WebSocketSession session, PongMessage message) throws Exception {
        clientSessionDisconnectMonitor.onPong(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        try {
            clientSessionDisconnectMonitor.onClose(session);
            publisher.removeSession(session);
        } catch (Exception e) {
            log.error("Unexpected error on afterConnectionClosed(): {}", e.getMessage(), e);
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session){
        try {
            RTWelcomeMessage welcomeMessage = RTWelcomeMessage.builder().welcomeInfo("Welcome to the Dex Realtime API").version("1.0").build();
            session.sendMessage(RTServerUtil.toTextMessage(welcomeMessage));
            clientSessionDisconnectMonitor.onConnect(session);
        } catch (IOException e) {
            log.error("Error on sending welcome message to client", e);
        }
    }

    private DexrtRequest getRequest(WebSocketSession session, TextMessage message) {
        DexrtRequest result = null;
        try {
            result = OBJECT_MAPPER.readValue(message.getPayload(), DexrtRequest.class);
        } catch (IOException e) {
            log.error("illegal request", e);
            responseWithError(session, String.format("illegal request: %s", message.getPayload()));
        }
        return result;
    }

    private void responseWithError(WebSocketSession session, String errorMessage) {
        try {
            session.sendMessage(RTServerUtil.toTextMessage(new RTErrorMessage(errorMessage)));
        } catch (IOException ioe) {
            log.warn("Error sending problem response to client '{}'", errorMessage);
        }
    }

    private class SystemTask implements Runnable {
        private final DexrtRequest clientRequestVO;
        private final OperationRequestType operationRequestType;
        private final WebSocketSession session;

        public SystemTask(DexrtRequest clientRequestVO, OperationRequestType operationRequestType, WebSocketSession session) {
            this.clientRequestVO = clientRequestVO;
            this.operationRequestType = operationRequestType;
            this.session = session;
        }

        @Override
        public void run() {
            try {
                switch (operationRequestType) {
                    case PING:
                        session.sendMessage(RTServerUtil.toTextMessage(new RTSystemTaskMessage("pong")));
                        break;
                    default:
                        responseWithError(session, String.format("Unknown operation '%s' in request'", clientRequestVO.getOperation()));

                }
            } catch (Exception e) {
                log.warn("Unable process client's system request: {}\n\terror: {}", clientRequestVO.toString(), e.getMessage());
            }
        }
    }

    private static class ClientSessionDisconnectMonitor {
        private static final int DISCONNECT_AFTER_NO_PONG_SECONDS = 30;

        private final Map<String, ScheduledExecutorService> scheduledPingHandlersMap = new HashMap<>();

        private final Map<String, Long> lastClientPongMap = new HashMap<>();

        public void onConnect(WebSocketSession session) {
            lastClientPongMap.put(session.getId(), System.currentTimeMillis());
            ScheduledExecutorService scheduledExecutorService = Executors.newSingleThreadScheduledExecutor();
            scheduledExecutorService.scheduleAtFixedRate(() -> {
                long lastClientPong = lastClientPongMap.get(session.getId());
                if ((System.currentTimeMillis() - lastClientPong) > DISCONNECT_AFTER_NO_PONG_SECONDS * 60 * 1000) {
                    log.warn(String.format("Client did not send pong more than %s seconds. Close the session", DISCONNECT_AFTER_NO_PONG_SECONDS));
                    try {
                        session.close(CloseStatus.SESSION_NOT_RELIABLE);
                    } catch (Exception e) {
                        log.error("Exception duting close session", e);
                    }

                } else {
                    try {
                        session.sendMessage(new PingMessage());
                    } catch (Exception e) {
                        log.error("Error during send ping message", e);
                    }
                }

            }, 10, 10, TimeUnit.SECONDS);

            scheduledPingHandlersMap.put(session.getId(), scheduledExecutorService);
        }

        public void onClose(WebSocketSession session) {
            String sessionId = session.getId();
            scheduledPingHandlersMap.remove(sessionId).shutdown();
            lastClientPongMap.remove(sessionId);
        }

        public void onPong(WebSocketSession session) {
            lastClientPongMap.put(session.getId(), System.currentTimeMillis());
        }
    }
}
