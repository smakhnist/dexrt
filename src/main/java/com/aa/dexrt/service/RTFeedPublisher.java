package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.api.request.StrategyType;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.databank.DatabankService;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.IPriceUpdateListener;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.publisher.DexArbSubscriptionItemsHandler;
import com.aa.dexrt.service.publisher.FastBenchmarkQuoteHandler;
import com.aa.dexrt.util.RTServerUtil;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.dexrt.util.Tuple;
import com.aa.ira.common.ntp.NtpDateProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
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

    private final Map<SubscriptionItem, PriceResponse> prevResponseCache = new ConcurrentHashMap<>();
    private final Map<SubscriptionItem, PriceResponse> currentResponseCache = new ConcurrentHashMap<>();

    private final Map<InstrumentKey, Set<SubscriptionItem>> keyToSubscriptionItems = new ConcurrentHashMap<>();
    private final Map<String, Set<SubscriptionItem>> databankDependentSubscriptionItems = new ConcurrentHashMap<>();

    private final DatabankService databankService;

    private final AtomicBoolean isRunning = new AtomicBoolean();

    @Value("${dexrt.consider.databank.diff:false}")
    private boolean considerDatabankDiff;

    public void start() {
        if (!isRunning.get()) {
            blockchainPriceService.start();
            if (considerDatabankDiff) {
                databankService.subscribe((pair, databankQuote) -> {
                    Set<SubscriptionItem> subscriptionItems = Optional.ofNullable(databankDependentSubscriptionItems.get(pair)).orElse(Collections.emptySet());

                    for (SubscriptionItem subscriptionItem : subscriptionItems) {
                        Set<WebSocketSession> sessions = sessionsMap.get(subscriptionItem);
                        for (WebSocketSession session : sessions) {
                            onNewFeedUpdate(subscriptionItem, instrument, priceRecord, actualAmountMultipliers.get(i));
                        }
                    }

                    List<Instrument> instruments = pairToInstruments.get(pair);
                    if(!CollectionUtils.isEmpty(instruments)) { // list can be null. check is mandatory.
                        for (Instrument instrument : instruments) {
                            Map<Double, PriceResponse> offerToPriceResponse = lastPricesMap.get(instrument.getKey());
                            if (offerToPriceResponse != null) {
                                int i = 0;
                                for (Map.Entry<Double, PriceResponse> entry : offerToPriceResponse.entrySet()) {
                                    PriceRecord priceRecord = buildPriceRecord(entry.getValue(), databankQuote);
                                    if (priceRecord != null) {
                                        priceRecord.setIsPrimaryUpdate(false);
                                        if (feedListener != null) {

                                        }
                                    }
                                    ++i;
                                }
                            }
                        }
                    }
                });
            }
            blockchainPriceService.addPriceUpdateListener(new IPriceUpdateListener() {
                @Override
                public void onBegin(InstrumentKey instrumentKey) {
                    prevResponseCache.putAll(currentResponseCache);
                    currentResponseCache.clear();
                }

                @Override
                public void onPriceUpdate(InstrumentKey instrumentKey) {
                    Instrument instrument = instrumentService.getInstrumentByKey(instrumentKey);

                    // new instance cause keyToSubscriptionItems list values are mutable on removeSession()
                    if (!CollectionUtils.isEmpty(keyToSubscriptionItems.get(instrumentKey))) {
                        List<SubscriptionItem> subscriptionItems = new ArrayList<>(keyToSubscriptionItems.get(instrumentKey));
                        List<SubscriptionItem> dexArbItems = new ArrayList<>();
                        List<SubscriptionItem> spreadHuntOrBinanceExitItems = new ArrayList<>();
                        for (SubscriptionItem item : subscriptionItems) {
                            if (item.getStrategyType() == StrategyType.DEX_ARBITRAGE) {
                                dexArbItems.add(item);
                            } else if (item.getStrategyType() == StrategyType.BINANCE_EXIT || item.getStrategyType() == StrategyType.SPREAD_HUNT){
                                spreadHuntOrBinanceExitItems.add(item);
                            } else {
                                throw new IllegalStateException(String.format("Unexpected StrategyType '%s'", item.getStrategyType()))
                            }
                        }
                        new DexArbSubscriptionItemsHandler(blockchainPriceService).handle(dexArbItems, instrument, currentResponseCache,
                                subscriptionItemPriceResponseTuple -> onNewFeedUpdate(subscriptionItemPriceResponseTuple.getV1(), subscriptionItemPriceResponseTuple.getV2(), null, true));

                        new FastBenchmarkQuoteHandler(blockchainPriceService).handle(spreadHuntOrBinanceExitItems, instrument, currentResponseCache,
                                subscriptionItemPriceResponseTuple -> onNewFeedUpdate(subscriptionItemPriceResponseTuple.getV1(), subscriptionItemPriceResponseTuple.getV2(), null, true));

                        List<Tuple<SubscriptionItem, PriceResponse>> feedUpdates = new ArrayList<>();
                        for (SubscriptionItem subscriptionItem : subscriptionItems) {
                            try {
                                PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, subscriptionItem.getAmount());
                                if (priceResponse != null) {
                                    if (considerDatabankDiff && !checkDatabankDiffPositive(priceResponse, instrument.getPair())) {
                                        break;
                                    }

                                    PriceResponse prevResponse = prevResponseCache.get(subscriptionItem);
                                    if (priceResponse.hasPriceChanged(prevResponse)) {
                                        feedUpdates.add(new Tuple<>(subscriptionItem, priceResponse));
                                    }
                                    prevResponseCache.put(subscriptionItem, priceResponse);
                                }
                            } catch (Exception e) {
                                log.error("Can not get price", e);
                            }
                        }

                        for (int i = feedUpdates.size() - 1; i >= 0; i--) { // sending in desc order (larger amount first)
                            Tuple<SubscriptionItem, PriceResponse> feedUpdate = feedUpdates.get(i);
                            onNewFeedUpdate(feedUpdate.getV1(), feedUpdate.getV2(), null, tr);
                        }
                    }
                }
            });
            isRunning.set(true);
        } else {
            throw new UnsupportedOperationException("Dexrt engine is already running");
        }
    }

    private boolean checkDatabankDiffPositive(PriceResponse priceResponse, String pair) {
        DatabankQuote databankQuote = databankService.lastQuote(pair);
        if (databankQuote == null){
            return true;
        }
        return priceResponse.getAskPrice() < databankQuote.getBid();
    }

    public void stop() {
        isRunning.set(false);
        try {
            blockchainPriceService.stop();
        } catch (IOException e) {
            log.error("Error on stopping blockchainPriceService", e);
        }
        if (considerDatabankDiff) {
            try {
                databankService.stop();
            } catch (Exception e) {
                log.error("Error on stopping databankService", e);
            }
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
                keyToSubscriptionItems.putIfAbsent(instrumentKey, new TreeSet<>(Comparator.comparingDouble(SubscriptionItem::getAmount))); // sort in asc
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
                prevResponseCache.remove(subscriptionItem);
                currentResponseCache.remove(subscriptionItem);
            }

            for (Map.Entry<InstrumentKey, Set<SubscriptionItem>> entry : keyToSubscriptionItems.entrySet()){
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

    private void onNewFeedUpdate(SubscriptionItem subscriptionItem, PriceResponse priceResponse, DatabankQuote databankQuote, boolean isPrimary) {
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
                .benchmarkQuote(databankQuote)
                .isPrimaryUpdate(isPrimary)
                .build();
        TextMessage message = RTServerUtil.toTextMessage(dexOfferRT);
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
        synchronized (webSocketSessions) { // yes. while iterating we must synchronize with list being modified in removeSession() from another thread
            for (WebSocketSession session : webSocketSessions) {
                respondToSession(session, message);
            }
        }
    }

    private void respondToSession(WebSocketSession session, TextMessage message) {
        ThreadPoolExecutor sessionDeliveryExecutor = sessionIdToDeliveryExecutor.get(session.getId());
        sessionDeliveryExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    session.sendMessage(message);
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
        prevResponseCache.clear();
        currentResponseCache.clear();
        sessionIdToItems.clear();
        sessionIdToDeliveryExecutor.clear();
        keyToSubscriptionItems.clear();
    }
}
