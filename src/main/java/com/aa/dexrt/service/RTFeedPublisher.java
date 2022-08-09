package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.api.request.StrategyType;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.SubscriptionItemKey;
import com.aa.dexrt.service.databank.DatabankService;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.IPriceUpdateListener;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.publisher.BenchmarkQuoteHandler;
import com.aa.dexrt.service.publisher.CurrentMapCompleteUpdateHandler;
import com.aa.dexrt.service.publisher.DexArbSubscriptionItemsHandler;
import com.aa.dexrt.service.publisher.predicates.BenchmarkQuotePredicate;
import com.aa.dexrt.service.publisher.predicates.DexArbPredicate;
import com.aa.dexrt.util.RTServerUtil;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.dexrt.util.Triple;
import com.aa.ira.common.ntp.NtpDateProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import static java.util.Comparator.comparingDouble;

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

    private final Map<SubscriptionItemKey, PriceResponse> prevResponseCache = new ConcurrentHashMap<>();
    private final Map<SubscriptionItemKey, PriceResponse> currentResponseCache = new ConcurrentHashMap<>();

    private final Map<InstrumentKey, List<SubscriptionItem>> keyToSubscriptionItems = new ConcurrentHashMap<>();
    private final Map<String, List<SubscriptionItem>> databankDependentSubscriptionItems = new ConcurrentHashMap<>();

    private final DatabankService databankService;
    private final BenchmarkQuotePredicate benchmarkQuotePredicate;
    private final DexArbPredicate dexArbPredicate;
    private final Map<String, Set<String>> allUpdatesMapping = new ConcurrentHashMap<>(); // pair -> Set of session Ids (pairs to deliver all updates for active positions)
    private final Map<String, String> clientIdToSessionIdMapping = new HashMap<>();
    private Long latestBlockNumber;

    private final AtomicBoolean isRunning = new AtomicBoolean();

    public void start() {
        if (!isRunning.get()) {
            blockchainPriceService.start();
            databankService.subscribe((pair, databankQuote) -> {
                healthMonitor.getLastDatabankUpdateTime().set(databankQuote.getLocalTime());
                List<SubscriptionItem> subscriptionItems = Optional.ofNullable(databankDependentSubscriptionItems.get(pair)).orElse(Collections.emptyList());

                for (SubscriptionItem subscriptionItem : subscriptionItems) {
                    PriceResponse priceResponse = currentResponseCache.getOrDefault(subscriptionItem.getKey(), prevResponseCache.get(subscriptionItem.getKey()));
                    if (priceResponse != null) {
                        if (benchmarkQuotePredicate.testPopulate(priceResponse, databankQuote)) {
                            onNewFeedUpdateAllSessions(subscriptionItem, priceResponse, databankQuote, false);
                        } else {
                            Set<String> allUpdatesSessionIds = allUpdatesMapping.get(pair);
                            if (!CollectionUtils.isEmpty(allUpdatesSessionIds)) {
                                Set<WebSocketSession> allSubscriptionItemSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
                                Set<WebSocketSession> sessionsForAllUpdates = allSubscriptionItemSessions.stream().filter(s -> allUpdatesSessionIds.contains(s.getId())).collect(Collectors.toSet());
                                onNewFeedUpdateSpecificSessions(subscriptionItem, priceResponse, databankQuote, false, sessionsForAllUpdates);
                            }
                        }
                    }
                }
            });

            blockchainPriceService.addPriceUpdateListener(new IPriceUpdateListener() {
                @Override
                public void onInit(long blockNumber) {
                    latestBlockNumber = blockNumber;
                    prevResponseCache.putAll(currentResponseCache);
                    currentResponseCache.clear();
                }

                @Override
                public void onPriceUpdateSupply(InstrumentKey instrumentKey) {
                    Instrument instrument = instrumentService.getInstrumentByKey(instrumentKey);

                    List<SubscriptionItem> subscriptionItems = keyToSubscriptionItems.get(instrumentKey);
                    if (!CollectionUtils.isEmpty(subscriptionItems)) {
                        List<SubscriptionItem> dexArbItems = new ArrayList<>();
                        List<SubscriptionItem> spreadHuntOrBinanceExitItems = new ArrayList<>();
                        for (SubscriptionItem item : subscriptionItems) {
                            if (item.getStrategyType() == StrategyType.DEX_ARBITRAGE) {
                                dexArbItems.add(item);
                            } else if (item.getStrategyType() == StrategyType.BINANCE_EXIT || item.getStrategyType() == StrategyType.SPREAD_HUNT){
                                spreadHuntOrBinanceExitItems.add(item);
                            } else {
                                throw new IllegalStateException(String.format("Unexpected StrategyType '%s'", item.getStrategyType()));
                            }
                        }
                        List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> feedUpdates = new DexArbSubscriptionItemsHandler(blockchainPriceService, dexArbPredicate).handle(dexArbItems, instrument, currentResponseCache);
                        sendFeedUpdatesDescOrder(feedUpdates);

                        Supplier<DatabankQuote> databankQuoteSupplier = () -> databankService.lastQuote(instrument.getPair());
                        new BenchmarkQuoteHandler(blockchainPriceService, benchmarkQuotePredicate, databankQuoteSupplier).handle(spreadHuntOrBinanceExitItems, instrument, currentResponseCache);
                        sendFeedUpdatesDescOrder(feedUpdates);
                    }
                }

                private void sendFeedUpdatesDescOrder(List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> feedUpdates) {
                    for (int i = feedUpdates.size() - 1; i >= 0; i--) { // sending in desc order (larger amount first)
                        Triple<SubscriptionItem, PriceResponse, DatabankQuote> feedUpdate = feedUpdates.get(i);
                        onNewFeedUpdateAllSessions(feedUpdate.getV1(), feedUpdate.getV2(), feedUpdate.getV3(), true);
                    }
                }

                public void onPriceUpdatePersistCache(InstrumentKey instrumentKey) {
                    Instrument instrument = instrumentService.getInstrumentByKey(instrumentKey);
                    List<SubscriptionItem> subscriptionItemList = keyToSubscriptionItems.get(instrumentKey);
                    if (!CollectionUtils.isEmpty(subscriptionItemList)) {
                        List<SubscriptionItem> itemsNotYetProcessed = subscriptionItemList.stream().dropWhile(item -> currentResponseCache.containsKey(item.getKey())).collect(Collectors.toList());

                        new CurrentMapCompleteUpdateHandler(blockchainPriceService).handle(itemsNotYetProcessed, instrument, currentResponseCache);

                        feedDexUpdatesForAllUpdatesSubscribers(instrumentKey, subscriptionItemList);
                    }
                }

                private void feedDexUpdatesForAllUpdatesSubscribers(InstrumentKey instrumentKey, List<SubscriptionItem> subscriptionItemList) {
                    Set<String> allUpdatesSessionIds = allUpdatesMapping.get(instrumentKey.getPair());
                    if (!CollectionUtils.isEmpty(allUpdatesSessionIds)) {
                        for (SubscriptionItem subscriptionItem : subscriptionItemList) {
                            PriceResponse priceResponse = currentResponseCache.get(subscriptionItem.getKey());
                            if (priceResponse != null) {
                                Set<WebSocketSession> allSubscriptionItemSessions = sessionsMap.get(subscriptionItem);
                                if (!CollectionUtils.isEmpty(allSubscriptionItemSessions)) {
                                    Set<WebSocketSession> sessionsForAllUpdates =
                                            allSubscriptionItemSessions.stream().filter(s -> allUpdatesSessionIds.contains(s.getId())).collect(Collectors.toSet());
                                    DatabankQuote databankQuote = databankService.lastQuote(instrumentKey.getPair());
                                    onNewFeedUpdateSpecificSessions(subscriptionItem, priceResponse, databankQuote, true, sessionsForAllUpdates);
                                }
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

        try {
            databankService.stop();
        } catch (Exception e) {
            log.error("Error on stopping databankService", e);
        }

        closeAllSessions();
    }

    public void addSession(List<SubscriptionItem> items, WebSocketSession session, String clientId) {
        if (isRunning.get()) { // do not accept new sessions if engine not running
            clientIdToSessionIdMapping.put(clientId, session.getId());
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

                databankDependentSubscriptionItems.putIfAbsent(instrumentKey.getPair(), new ArrayList<>());
                databankDependentSubscriptionItems.get(instrumentKey.getPair()).add(item);
            }

            for (List<SubscriptionItem> listsToSort : keyToSubscriptionItems.values()){
                listsToSort.sort(comparingDouble(SubscriptionItem::getAmount)); // yes, ascending! sorting!
            }

            for (List<SubscriptionItem> listsToSort : databankDependentSubscriptionItems.values()){
                listsToSort.sort((o1, o2) -> Double.compare(o2.getAmount(), o1.getAmount())); // yes, descending! sorting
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
                prevResponseCache.remove(subscriptionItem.getKey());
                currentResponseCache.remove(subscriptionItem.getKey());
            }

            for (Map.Entry<InstrumentKey, List<SubscriptionItem>> entry : keyToSubscriptionItems.entrySet()){
                entry.getValue().remove(subscriptionItem);
            }

            for (Map.Entry<String, List<SubscriptionItem>> entry : databankDependentSubscriptionItems.entrySet()){
                entry.getValue().remove(subscriptionItem);
            }
        }
        sessionIdToItems.remove(session.getId());
        sessionIdToDeliveryExecutor.remove(session.getId());

        for (Set<String> allUpdatesSessionsIds : allUpdatesMapping.values()) {
            allUpdatesSessionsIds.remove(session.getId());
        }
        clientIdToSessionIdMapping.entrySet().removeIf(e->e.getValue().equals(session.getId())); // removing clientId record
    }

    public List<String> putAllUpdatesEntry(String clientId, String pair) {
        String sessionId = Objects.requireNonNull(clientIdToSessionIdMapping.get(clientId), "Session isn't found for the clientId");
        if (!sessionIdToItems.containsKey(sessionId)) {
            throw new IllegalArgumentException("Undefined sessionId to add entry. Seems session isn't subscribed to DexRT");
        }
        allUpdatesMapping.putIfAbsent(pair, new HashSet<>());
        allUpdatesMapping.get(pair).add(sessionId);

        return allUpdatesMapping.entrySet().stream().filter(e -> e.getValue().contains(sessionId)).map(Map.Entry::getKey).collect(Collectors.toList());
    }

    public List<String> removeAllUpdatesEntry(String clientId, String pair) {
        String sessionId = Objects.requireNonNull(clientIdToSessionIdMapping.get(clientId), "Session isn't found for the clientId");
        Set<String> sessionIds = allUpdatesMapping.getOrDefault(pair, Collections.emptySet());
        boolean remove = sessionIds.remove(sessionId);
        if (!remove) {
            throw new IllegalArgumentException(String.format("Unexpected pair '%s'. No allUpdates subscriptions for this session and pair.", pair));
        }
        return allUpdatesMapping.entrySet().stream().filter(e -> e.getValue().contains(sessionId)).map(Map.Entry::getKey).collect(Collectors.toList());
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        return RTFeedPublisherStats.builder()
                .activeSessions(sessionIdToItems.size())
                .subscriptionItems(sessionsMap.size())
                .allUpdatesMapping(allUpdatesMapping)
                .build();
    }

    private void onNewFeedUpdateAllSessions(SubscriptionItem subscriptionItem, PriceResponse priceResponse, DatabankQuote databankQuote, boolean isPrimary) {
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
        onNewFeedUpdateSpecificSessions(subscriptionItem, priceResponse, databankQuote, isPrimary, webSocketSessions);
    }

    private void onNewFeedUpdateSpecificSessions(SubscriptionItem subscriptionItem, PriceResponse priceResponse, DatabankQuote databankQuote, boolean isPrimary, Set<WebSocketSession> sessionsToUpdate) {
        if (!CollectionUtils.isEmpty(sessionsToUpdate)) {
            TextMessage message = getDexOfferRTAsTextMessage(subscriptionItem, priceResponse, databankQuote, isPrimary);
            synchronized (sessionsToUpdate) { // yes. while iterating we must synchronize with list being modified in de() from another thread
                for (WebSocketSession session : sessionsToUpdate) {
                    respondToSession(session, message);
                }
            }
        }
    }

    private TextMessage getDexOfferRTAsTextMessage(SubscriptionItem subscriptionItem, PriceResponse priceResponse, DatabankQuote databankQuote, boolean isPrimary) {
        DexOfferRT dexOfferRT = DexOfferRT.builder()
                .pair(subscriptionItem.getPair())
                .dex(subscriptionItem.getDex())
                .ask(priceResponse.getAskPrice())
                .bid(priceResponse.getBidPrice())
                .askPath(priceResponse.getAskPath())
                .bidPath(priceResponse.getBidPath())
                .amount(subscriptionItem.getAmount())
                .latestChangeBlockNumber(latestBlockNumber)
                .time(priceResponse.getTime())
                .departureTime(NtpDateProvider.getAsLong())
                .benchmarkQuote(databankQuote)
                .isPrimaryUpdate(isPrimary)
                .build();
        return RTServerUtil.toTextMessage(dexOfferRT);
    }

    private void respondToSession(WebSocketSession session, TextMessage message) {
        ThreadPoolExecutor sessionDeliveryExecutor = sessionIdToDeliveryExecutor.get(session.getId());
        sessionDeliveryExecutor.execute(() -> {
            try {
                session.sendMessage(message);
            } catch (Exception e) {
                log.error("Some exception raised: {}", e.getMessage(), e);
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
        prevResponseCache.clear();
        currentResponseCache.clear();
        sessionIdToItems.clear();
        sessionIdToDeliveryExecutor.clear();
        keyToSubscriptionItems.clear();
        databankDependentSubscriptionItems.clear();
        allUpdatesMapping.clear();
        clientIdToSessionIdMapping.clear();
    }
}
