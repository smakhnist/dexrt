package com.aa.dexrt.service;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.aa.dexrt.api.ClientRequestVO;
import com.aa.dexrt.api.ConnectionResponseVO;
import com.aa.dexrt.api.OfferRT;
import com.aa.dexrt.api.OperationRequestType;
import com.aa.dexrt.api.RTErrorResponseVO;
import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.repository.InstrumentRepository;
import com.aa.dexrt.util.RTServerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Slf4j
@Component
public class RTServerWebSocketHandler extends TextWebSocketHandler {
    private DexPriceCallerService dexPriceCallerService;
    private InstrumentRepository instrumentRepository;

    @Getter
    class Key{
        private final boolean isAsk;
        private final int amount;
    }

    private static class Publishers {
        private final RTFeedPublisher<DexPriceResponse, OfferRT> bidPublisher;
        private final RTFeedPublisher<DexPriceResponse, OfferRT> askPublisher;
        private final List<RTFeedPublisher<?, ?>> allList;

        public Publishers() {
            RTFeedPublisher.IFeedToVOTransformer<DexPriceResponse, OfferRT> transformer = dexPriceResponse -> new OfferRT(dexPriceResponse.getPrice());
            bidPublisher = new RTFeedPublisher<>(transformer);
            askPublisher = new RTFeedPublisher<>(transformer);
            allList = List.of(askPublisher, bidPublisher);
        }

        public List<RTFeedPublisher<?, ?>> list(){
            return allList;
        }
    }

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private final Publishers publishers = new Publishers();

    private void handleSubscribeOperation(WebSocketSession session, ClientRequestVO requestVO, OperationRequestType operationRequestType) {
        Set<String> symbols = new HashSet<>(requestVO.getSymbols());
        for (String symbol : symbols) {
            switch (operationRequestType) {
                case SUBSCRIBE_ASKS:
                    publishers.askPublisher.addSession(symbol, session);
                    break;
                case SUBSCRIBE_BIDS:
                    publishers.bidPublisher.addSession(symbol, session);
                    break;
                default:
                    log.error(String.format("Undefined '%s' operation", operationRequestType));
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        for (RTFeedPublisher<?, ?> publisher : publishers.list()) {
            try {
                publisher.removeSession(session);
            } catch (Exception e) {
                log.error("Unexpected error on afterConnectionClosed(): {}", e.getMessage(), e);
            }
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        try {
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
