package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import com.aa.dexrt.api.ClientRequestVO;
import com.aa.dexrt.api.ConnectionResponseVO;
import com.aa.dexrt.api.OperationRequestType;
import com.aa.dexrt.api.RTErrorResponseVO;
import com.aa.dexrt.domain.Dex;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.repository.InstrumentRepository;
import com.aa.dexrt.util.InstrumentUtil;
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
    private final InstrumentRepository instrumentRepository;
    private final HealthMonitor healthMonitor;

    private final ExecutorService systemRequestsHandler = Executors.newSingleThreadExecutor();

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();


    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) {
        ClientRequestVO requestVO = getRequest(session, message);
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

    private void handleSubscribeOperation(WebSocketSession session, ClientRequestVO requestVO, OperationRequestType operationRequestType) {
        Set<String> pairs = new HashSet<>(requestVO.getPairs());
        Dex dex = Dex.fromString(requestVO.getDex());
        List<Instrument> instruments = instrumentRepository.findAllByPairInAndDexIs(pairs, dex);
        if (instruments.size() != pairs.size()) {
            throw new IllegalStateException(String.format("Following pairs are missing in DexRT database %s for %s", getMissingPairs(instruments, pairs), dex));
        }
        Map<String, Instrument> pairToInstrument = instruments.stream().collect(Collectors.toMap(Instrument::getPair, i -> i, (a, b) -> b));

        boolean isAskRequest = EnumSet.of(OperationRequestType.SUBSCRIBE_ASK, OperationRequestType.SUBSCRIBE_BID_ASK).contains(operationRequestType);
        boolean isBidRequest = EnumSet.of(OperationRequestType.SUBSCRIBE_BID, OperationRequestType.SUBSCRIBE_BID_ASK).contains(operationRequestType);
        Map<String, List<String>> quoteCurrencyToPairsMap = InstrumentUtil.buildQuoteCurrencyToPairsMap(pairs);

        List<SubscriptionItem> subscriptionItems = new ArrayList<>();
        for (Map.Entry<String, Number> entry : requestVO.getAmount().entrySet()) {
            String quoteCurrency = entry.getKey();
            double amount = entry.getValue().doubleValue();
            List<String> quoteCurrencyPairs = quoteCurrencyToPairsMap.getOrDefault(quoteCurrency, Collections.emptyList());
            for (String pair : quoteCurrencyPairs) {
                Instrument instrument = pairToInstrument.get(pair);
                SubscriptionItem.SubscriptionItemBuilder subscriptionItemBuilder = SubscriptionItem.builder()
                        .pair(pair)
                        .quoteCurrency(quoteCurrency)
                        .tokenId(instrument.getTokenId())
                        .amount(amount);

                if (isAskRequest) {
                    subscriptionItems.add(subscriptionItemBuilder.isAsk(true).build());
                }
                if (isBidRequest) {
                    subscriptionItems.add(subscriptionItemBuilder.isAsk(false).build());
                }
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
            session.sendMessage(RTServerUtil.toTextMessage(new ConnectionResponseVO()));
        } catch (IOException e) {
            log.error("Error on sending welcome message to client", e);
        }
    }

    private ClientRequestVO getRequest(WebSocketSession session, TextMessage message) {
        ClientRequestVO result = null;
        try {
            result = OBJECT_MAPPER.readValue(message.getPayload(), ClientRequestVO.class);
        } catch (IOException e) {
            responseWithError(session, String.format("illegal request: %s", message.getPayload()));
        }
        return result;
    }

    private void responseWithError(WebSocketSession session, String errorMessage) {
        try {
            session.sendMessage(RTServerUtil.toTextMessage(new RTErrorResponseVO(errorMessage)));
        } catch (IOException ioe) {
            log.warn("Error sending problem response to client '{}'", errorMessage);
        }
    }

    private List<String> getMissingPairs(List<Instrument> instruments, Set<String> pairs) {
        List<String> instrumentsPairs = instruments.stream().map(Instrument::getPair).collect(Collectors.toList());
        return pairs.stream().filter(pair -> !instrumentsPairs.contains(pair)).collect(Collectors.toList());
    }

    private class SystemTask implements Runnable {
        private final ClientRequestVO clientRequestVO;
        private final OperationRequestType operationRequestType;
        private final WebSocketSession session;

        public SystemTask(ClientRequestVO clientRequestVO, OperationRequestType operationRequestType, WebSocketSession session) {
            this.clientRequestVO = clientRequestVO;
            this.operationRequestType = operationRequestType;
            this.session = session;
        }

        @Override
        public void run() {
            try {
                switch (operationRequestType) {
                    case PING:
                        session.sendMessage(new TextMessage("pong"));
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
