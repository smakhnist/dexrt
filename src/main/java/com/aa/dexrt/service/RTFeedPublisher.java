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
import java.util.stream.Collectors;

import com.aa.dexrt.api.DexOfferLevel;
import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.domain.ClientSubscription;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.CachedPriceService;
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
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTFeedPublisher {
    private final BlockchainPriceService blockchainPriceService;
    private final HealthMonitor healthMonitor;
    private final CachedPriceService cachedPriceService;

    private final Map<String, List<ClientSubscription>> pairToSubscriptions = new ConcurrentHashMap<>();
    private final Map<String, ClientSubscription> sessionIdToSubscription = new ConcurrentHashMap<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();

    public void start() {
        if (!isRunning.get()) {
            blockchainPriceService.start();

            blockchainPriceService.addPriceUpdateListener(new IPriceUpdateListener() {

                @Override
                public void onUpdate(DexPair dexPair) {
                    processInstrument(dexPair);
                }

                private void processInstrument(DexPair dexPair) {
                    List<ClientSubscription> clientSubscriptionList = pairToSubscriptions.getOrDefault(dexPair.getPair(), Collections.emptyList());

                    Set<Double> levelsToObtainForKey = new HashSet<>();
                    for (ClientSubscription clientSubscription : clientSubscriptionList){
                        levelsToObtainForKey.addAll(clientSubscription.getAmounts().get(dexPair.getPair()));
                    }

                    for (Double levelSize : levelsToObtainForKey) {
                        PriceResponse priceResponse = blockchainPriceService.getPrice(dexPair, levelSize);
                        cachedPriceService.addPriceToCache(dexPair, priceResponse);
                    }
                }

                @Override
                public void onUpdateCompleted(List<DexPair> updated, long blockNumber) {
                    Set<String> updatedPairs = updated.stream().map(DexPair::getPair).collect(Collectors.toSet());
                    for (String pair : updatedPairs) {
                        List<ClientSubscription> clientSubscriptionList = pairToSubscriptions.get(pair);
                        if (!CollectionUtils.isEmpty(clientSubscriptionList)) {

                            Map<Double, DexOfferLevel> bestAsks = cachedPriceService.getBestAsksForPair(pair);
                            Map<Double, DexOfferLevel> bestBids = cachedPriceService.getBestBidsForPair(pair);

                            for (ClientSubscription subItem : clientSubscriptionList) {
                                Map<Double, DexOfferLevel> bidDexOfferLevelList = new HashMap<>();
                                Map<Double, DexOfferLevel> askDexOfferLevelList = new HashMap<>();
                                Set<Double> levelsToObtainForKey = subItem.getAmounts().get(pair);

                                for (Double levelSize : levelsToObtainForKey) {
                                    if (!CollectionUtils.isEmpty(bestBids) && bestBids.get(levelSize) != null) {
                                        DexOfferLevel bestPriceResponse = bestBids.get(levelSize);
                                        bidDexOfferLevelList.put(levelSize, bestPriceResponse);
                                    }

                                    if (!CollectionUtils.isEmpty(bestAsks) && bestAsks.get(levelSize) != null) {
                                        DexOfferLevel bestPriceResponse = bestAsks.get(levelSize);
                                        askDexOfferLevelList.put(levelSize, bestPriceResponse);
                                    }
                                }

                                DexOfferRT dexOfferRT = DexOfferRT.builder()
                                        .askLevels(askDexOfferLevelList)
                                        .bidLevels(bidDexOfferLevelList)
                                        .time(NtpDateProvider.getAsLong())
                                        .latestChangeBlockNumber(blockNumber)
                                        .pair(pair).build();

                                sendDexOffer(subItem, dexOfferRT);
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

    public void addSession(ClientSubscription clientSubscription) {
        WebSocketSession session = clientSubscription.getSession();

        if (isRunning.get()) { // do not accept new sessions if engine not running
            if (sessionIdToSubscription.containsKey(session.getId())) {
                clientSubscription.setExecutor(sessionIdToSubscription.get(session.getId()).getExecutor());
                sessionIdToSubscription.get(session.getId()).getAmounts().putAll(clientSubscription.getAmounts());
            } else {
                clientSubscription.setExecutor(ThreadUtil.newSingleThreadExecutorExposed());
                sessionIdToSubscription.put(session.getId(), clientSubscription);
            }
            for (Map.Entry<String, Set<Double>> entry : clientSubscription.getAmounts().entrySet()) {
                pairToSubscriptions.putIfAbsent(entry.getKey(), new ArrayList<>());
                pairToSubscriptions.get(entry.getKey()).add(clientSubscription);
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
        for (List<ClientSubscription> clientSubscriptions: pairToSubscriptions.values()) {
            clientSubscriptions.removeIf(clientSubscription -> clientSubscription.getSession().getId().equals(session.getId()));
        }

        ClientSubscription removedSubscription = sessionIdToSubscription.remove(session.getId());
        for (Map.Entry<String, Set<Double>> subscriptionItem : removedSubscription.getAmounts().entrySet()) {
            String pair = subscriptionItem.getKey();
            for (Double amount : subscriptionItem.getValue()) {
                // check is pair-amount not needed by other clients
                boolean toRemove = true;
                for (ClientSubscription clientSubscription : pairToSubscriptions.get(pair)) {
                    if (clientSubscription.getAmounts().get(pair).contains(amount)) {
                        toRemove = false;
                        break;
                    }
                }
                if (toRemove) {
                    cachedPriceService.removePairFromCache(pair, amount);
                }
            }
        }
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        int subscriptionItemAmount = 0;
        for (Map.Entry<String, List<ClientSubscription>> entry: pairToSubscriptions.entrySet()){
            Set<Double> amountsPerInstrument = new HashSet<>();
            for (ClientSubscription clientSubscription : entry.getValue()){
                amountsPerInstrument.addAll(clientSubscription.getAmounts().get(entry.getKey()));
            }
            subscriptionItemAmount += amountsPerInstrument.size();
        }

        return RTFeedPublisherStats.builder()
                .activeSessions(sessionIdToSubscription.size())
                .subscriptionItems(subscriptionItemAmount)
                .build();
    }

    private void sendDexOffer(ClientSubscription clientSubscription, DexOfferRT dexOfferRT) {
        dexOfferRT.setDepartureTime(NtpDateProvider.getAsLong());
        TextMessage message = RTServerUtil.toTextMessage(dexOfferRT);
        respondToSession(clientSubscription, message);
    }

    private void respondToSession(ClientSubscription clientSubscription, TextMessage message) {
        ThreadPoolExecutor sessionDeliveryExecutor = clientSubscription.getExecutor();
        sessionDeliveryExecutor.execute(() -> {
            try {
                clientSubscription.getSession().sendMessage(message);
            } catch (Exception e) {
                log.error("Some exception raised: {}", e.getMessage(), e);
            }
        });
        healthMonitor.getDeliveryPoolQueueSize().add(sessionDeliveryExecutor.getQueue().size());
    }

    private void closeAllSessions() {
        for (ClientSubscription clientSubscription : sessionIdToSubscription.values()) {
            WebSocketSession session = clientSubscription.getSession();
            try {
                session.close(CloseStatus.GOING_AWAY);
            } catch (Exception e) {
                log.warn("Unable to close active session {}", session.getId());
            }
        }
        pairToSubscriptions.clear();
        sessionIdToSubscription.clear();
    }
}
