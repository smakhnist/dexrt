package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.IPriceUpdateListener;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.RTServerUtil;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.ira.common.ntp.NtpDateProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTFeedPublisher {
    private final BlockchainPriceService blockchainPriceService;
    private final InstrumentService instrumentService;
    private final HealthMonitor healthMonitor;

    private final Map<SubscriptionItem, Set<WebSocketSession>> sessionsMap = new ConcurrentHashMap<>();
    private final Map<String, Set<SubscriptionItem>> sessionIdToItems = new HashMap<>();
    private final Map<String, ThreadPoolExecutor> sessionIdToDeliveryExecutor = new HashMap<>();

    private final Map<SubscriptionItem, PriceResponse> lastResponseCache = new ConcurrentHashMap<>();

    private final Map<InstrumentKey, List<SubscriptionItem>> keyToSubscriptionItems = new ConcurrentHashMap<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();

    public void start() {
        if (!isRunning.get()) {
            blockchainPriceService.start();
            blockchainPriceService.addPriceUpdateListener(new IPriceUpdateListener() {
                @Override
                public void onPriceUpdate(InstrumentKey instrumentKey) {
                    Instrument instrument = instrumentService.getInstrumentByKey(instrumentKey);

                    // new instance cause keyToSubscriptionItems list values are mutable on removeSession()
                    if (!CollectionUtils.isEmpty(keyToSubscriptionItems.get(instrumentKey))) {
                        List<SubscriptionItem> subscriptionItems = new ArrayList<>(keyToSubscriptionItems.get(instrumentKey));

                        for (SubscriptionItem subscriptionItem : subscriptionItems) {
                            try {
                                PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, subscriptionItem.getAmount());
                                if (priceResponse != null) {
                                    PriceResponse prevResponse = lastResponseCache.get(subscriptionItem);
                                    if (priceResponse.hasPriceChanged(prevResponse)) {
                                        onNewFeedUpdate(subscriptionItem, priceResponse);
                                    }
                                    lastResponseCache.put(subscriptionItem, priceResponse);
                                }
                            } catch (Exception e) {
                                log.error("Can not get price", e);
                            }
                        }
                    }
                }
            });
            isRunning.set(true);
        } else {
            throw new UnsupportedOperationException("Dexrt engine is already running");
        }
    }

    public void stop() {
        isRunning.set(false);
        try {
            blockchainPriceService.stop();
        } catch (IOException e) {
            log.error("Error on stopping blockchainPriceService", e);
        }
        closeAllSessions();
    }

    public void addSession(List<SubscriptionItem> items, WebSocketSession session) {
        if (isRunning.get()) { // do not accept new sessions if engine not running
            sessionIdToDeliveryExecutor.putIfAbsent(session.getId(), ThreadUtil.newSingleThreadExecutorExposed());
            sessionIdToItems.putIfAbsent(session.getId(), new HashSet<>());
            for (SubscriptionItem item : items) {
                sessionIdToItems.get(session.getId()).add(item);
                sessionsMap.putIfAbsent(item,
                        Collections.synchronizedSet(new HashSet<>()));  // yes synchronizedList is important. we iterating in respondToClients() in another thread
                sessionsMap.get(item).add(session);
                InstrumentKey instrumentKey = new InstrumentKey(item.getPair(), DexInfo.valueOf(item.getDex()));
                keyToSubscriptionItems.putIfAbsent(instrumentKey, new ArrayList<>());
                keyToSubscriptionItems.get(instrumentKey).add(item);
            }
        } else {
            try {
                session.close(CloseStatus.SERVER_ERROR);
            } catch (IOException e) {
                log.warn("Unable to close newly arrived session {}", session.getId());
            }
        }
    }

    public void removeSession(WebSocketSession session) {
        for (SubscriptionItem subscriptionItem : sessionIdToItems.getOrDefault(session.getId(), Collections.emptySet())) {
            Set<WebSocketSession> webSocketSessions = sessionsMap.get(subscriptionItem);
            webSocketSessions.remove(session);
            if (webSocketSessions.isEmpty()) {
                sessionsMap.remove(subscriptionItem);
                lastResponseCache.remove(subscriptionItem);
            }

            for (Map.Entry<InstrumentKey, List<SubscriptionItem>> entry : keyToSubscriptionItems.entrySet()){
                entry.getValue().remove(subscriptionItem);
            }
        }
        sessionIdToItems.remove(session.getId());
        sessionIdToDeliveryExecutor.remove(session.getId());
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        return RTFeedPublisherStats.builder()
                .activeSessions(sessionIdToItems.size())
                .subscriptionItems(sessionsMap.size())
                .build();
    }

    private void onNewFeedUpdate(SubscriptionItem subscriptionItem, PriceResponse priceResponse) {
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
        synchronized (webSocketSessions) { // yes. while iterating we must synchronize with list being modified in removeSession() from another thread
            for (WebSocketSession session : webSocketSessions) {
                respondToSession(subscriptionItem, priceResponse, session);
            }
        }
    }

    private void respondToSession(SubscriptionItem subscriptionItem, PriceResponse priceResponse, WebSocketSession session) {
        ThreadPoolExecutor sessionDeliveryExecutor = sessionIdToDeliveryExecutor.get(session.getId());
        sessionDeliveryExecutor.execute(new Runnable() {
            @Override
            public void run() {
                DexOfferRT dexOfferRT = DexOfferRT.builder()
                        .pair(subscriptionItem.getPair())
                        .dex(subscriptionItem.getDex())
                        .ask(priceResponse.getAskPrice())
                        .bid(priceResponse.getBidPrice())
                        .askPath(priceResponse.getAskPath())
                        .bidPath(priceResponse.getBidPath())
                        .amount(subscriptionItem.getAmount())
                        .latestChangeBlockNumber(priceResponse.getLatestChangeBlockNumber())
                        .time(priceResponse.getTime())
                        .departureTime(NtpDateProvider.getAsLong())
                        .build();
                try {
                    session.sendMessage(RTServerUtil.toTextMessage(dexOfferRT));
                } catch (Exception e) {
                    log.error("Some exception raised: {}", e.getMessage(), e);
                }
            }
        });
        healthMonitor.getDeliveryPoolQueueSize().add(sessionDeliveryExecutor.getQueue().size());
    }

    private void closeAllSessions() {
        Set<WebSocketSession> allSessions = new HashSet<>();
        for (Map.Entry<SubscriptionItem, Set<WebSocketSession>> entry : sessionsMap.entrySet()) {
            allSessions.addAll(entry.getValue());
        }
        for (WebSocketSession session : allSessions) {
            try {
                session.close(CloseStatus.GOING_AWAY);
            } catch (Exception e) {
                log.warn("Unable to close active session {}", session.getId());
            }
        }
        sessionsMap.clear();
        lastResponseCache.clear();
        sessionIdToItems.clear();
        sessionIdToDeliveryExecutor.clear();
        keyToSubscriptionItems.clear();
    }
}
