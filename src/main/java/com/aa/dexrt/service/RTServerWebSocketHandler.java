package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.aa.dexrt.api.RTErrorMessage;
import com.aa.dexrt.api.RTWelcomeMessage;
import com.aa.dexrt.api.RTSystemTaskMessage;
import com.aa.dexrt.api.request.DexrtRequest;
import com.aa.dexrt.api.request.InstrumentRequest;
import com.aa.dexrt.api.request.OperationRequestType;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.util.RTServerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTServerWebSocketHandler extends TextWebSocketHandler {
    private final RTFeedPublisher publisher;
    private final HealthMonitor healthMonitor;

    private final ExecutorService systemRequestsHandler = Executors.newSingleThreadExecutor();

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
                handleSubscribeOperation(session, requestVO, operationRequestType);
            } else {
                systemRequestsHandler.execute(new SystemTask(requestVO, operationRequestType, session));
            }
        } catch (Exception e) {
            log.warn("Unable process client's request: {}\n\terror: {}", message.getPayload(), e.getMessage());
            responseWithError(session, e.getMessage());
        }
    }

    private void handleSubscribeOperation(WebSocketSession session, DexrtRequest requestVO, OperationRequestType operationRequestType) {
        boolean isAskRequest = EnumSet.of(OperationRequestType.SUBSCRIBE_ASK, OperationRequestType.SUBSCRIBE_BID_ASK).contains(operationRequestType);
        boolean isBidRequest = EnumSet.of(OperationRequestType.SUBSCRIBE_BID, OperationRequestType.SUBSCRIBE_BID_ASK).contains(operationRequestType);

        List<SubscriptionItem> subscriptionItems = new ArrayList<>();
        for (InstrumentRequest instrumentRequest : requestVO.getInstruments()) {
            SubscriptionItem.SubscriptionItemBuilder subscriptionItemBuilder = SubscriptionItem.builder()
                    .pair(instrumentRequest.getPair())
                    .tokenId(instrumentRequest.getTokenId())
                    .quoteCurrencyTokenId(instrumentRequest.getQuoteCurrencyTokenId())
                    .amount(instrumentRequest.getAmount())
                    .dexTokenId(instrumentRequest.getDexTokenId());

            if (isAskRequest) {
                subscriptionItems.add(subscriptionItemBuilder.isAsk(true).build());
            }
            if (isBidRequest) {
                subscriptionItems.add(subscriptionItemBuilder.isAsk(false).build());
            }
        }

        publisher.addSession(subscriptionItems, session, isAskRequest && isBidRequest);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        try {
            publisher.removeSession(session);
            healthMonitor.getActiveSessions().decrementAndGet();
        } catch (Exception e) {
            log.error("Unexpected error on afterConnectionClosed(): {}", e.getMessage(), e);
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        try {
            healthMonitor.getActiveSessions().incrementAndGet();
            RTWelcomeMessage welcomeMessage = RTWelcomeMessage.builder().welcomeInfo("Welcome to the Dex Realtime API").version("1.0").build();
            session.sendMessage(RTServerUtil.toTextMessage(welcomeMessage));
        } catch (IOException e) {
            log.error("Error on sending welcome message to client", e);
        }
    }

    private DexrtRequest getRequest(WebSocketSession session, TextMessage message) {
        DexrtRequest result = null;
        try {
            result = OBJECT_MAPPER.readValue(message.getPayload(), DexrtRequest.class);
        } catch (IOException e) {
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
}
