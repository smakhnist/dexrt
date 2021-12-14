package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.PostConstruct;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.util.RTServerUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTFeedPublisher {
    private final DexPriceCallerService dexPriceCallerService;

    private final Map<SubscriptionItem, Set<WebSocketSession>> sessionsMap = new HashMap<>();
    private final Map<String, Set<SubscriptionItem>> sessionIdToItems = new HashMap<>();
    private final ExecutorService onNewFeedResponseExecutor = Executors.newSingleThreadExecutor();
    private List<WebSocketSession> sessionsToRemove = new ArrayList<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();

    @PostConstruct
    private void postConstruct() {
        new Thread(new EngineRunnable()).start();
    }

    private class EngineRunnable implements Runnable {

        @Override
        public void run() {
            isRunning.set(true);
            while (isRunning.get()) {
                for (Map.Entry<SubscriptionItem, Set<WebSocketSession>> entry : sessionsMap.entrySet()) {
                    SubscriptionItem subscriptionItem = entry.getKey();
                    // Set<WebSocketSession> sessions = entry.getValue();
                    DexPriceResponse dexPriceResponse =
                            dexPriceCallerService.call(subscriptionItem.getTokenId(), subscriptionItem.getQuoteCurrency(), subscriptionItem.getAmount(),
                                    subscriptionItem.isAsk());
                    if ("0".equals(dexPriceResponse.getError())) {
                        // todo @kate need add check if price has changed. Need to add cacheMap
                        onNewFeedUpdate(subscriptionItem, dexPriceResponse);
                    } else {
                        // todo kafka log
                    }
                }
                // processing remove session requests
                for (WebSocketSession sessionToRemove : sessionsToRemove) {
                    for (SubscriptionItem item : sessionIdToItems.getOrDefault(sessionToRemove.getId(), Collections.emptySet())) {
                        sessionsMap.get(item).remove(sessionToRemove);
                    }
                    sessionIdToItems.remove(sessionToRemove.getId());
                }
                sessionsToRemove.clear();
            }
        }
    }

    public void stop() {
        isRunning.set(false);
    }

    public void addSession(List<SubscriptionItem> items, WebSocketSession session) {
        sessionIdToItems.putIfAbsent(session.getId(), Collections.synchronizedSet(new HashSet<>())); // yes synchronizedList is essential.
        for (SubscriptionItem item : items) {
            sessionIdToItems.get(session.getId()).add(item);
            sessionsMap.putIfAbsent(item, new HashSet<>()); // yes synchronizedList is important.
            sessionsMap.get(item).add(session);
        }
    }

    public void removeSession(WebSocketSession session) {
        sessionsToRemove.add(session);
    }

    public void onNewFeedUpdate(SubscriptionItem subscriptionItem, DexPriceResponse dexPriceResponse) {
        onNewFeedResponseExecutor.execute(() -> respondToClients(subscriptionItem, dexPriceResponse));
    }

    private void respondToClients(SubscriptionItem subscriptionItem, DexPriceResponse feedItem) {
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
        synchronized (webSocketSessions) { // yes. while iterating we must synchronize with list being modified in removeSession() from another thread
            for (WebSocketSession session : webSocketSessions) {
                try {
                    respondToSession(subscriptionItem, feedItem, session);
                } catch (Exception e) { // yes any exception! (IllegalStateException might be thrown)
                    log.error("Some exception raised: {}", e.getMessage());
                }
            }
        }
    }

    private void respondToSession(SubscriptionItem subscriptionItem, DexPriceResponse dexPriceResponse, WebSocketSession session) throws IOException {
        DexOfferRT dexOfferRT = DexOfferRT.builder()
                .pair(subscriptionItem.getPair())
                .isAsk(subscriptionItem.isAsk())
                .price(dexPriceResponse.getPrice())
                .amount(subscriptionItem.getAmount())
                .time(dexPriceResponse.getApiResponseTime())
                .build();
        session.sendMessage(RTServerUtil.toTextMessage(dexOfferRT));
    }
}
