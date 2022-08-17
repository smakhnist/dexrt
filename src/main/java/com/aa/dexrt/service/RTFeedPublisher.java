package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;

import com.aa.dexrt.api.DexOfferLevel;
import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.ClientSubscription;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.domain.InstrumentUtil;
import com.aa.dexrt.domain.LevelItemKey;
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
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTFeedPublisher {
    private final BlockchainPriceService blockchainPriceService;
    private final InstrumentService instrumentService;
    private final HealthMonitor healthMonitor;

    private final Map<InstrumentKey, List<ClientSubscription>> keyToSubscriptions = new ConcurrentHashMap<>();
    private final Map<String, ClientSubscription> sessionIdToSubscription = new ConcurrentHashMap<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();

    public void start() {
        if (!isRunning.get()) {
            blockchainPriceService.start();

            blockchainPriceService.addPriceUpdateListener(new IPriceUpdateListener() {

                private final Map<InstrumentKey, DexOfferRT> multidexCrossPairCache = new HashMap<>();

                @Override
                public void onInit() {
                    multidexCrossPairCache.clear();
                }

                public void onUpdatePriority(InstrumentKey instrumentKey, long blockNumber) {
                    String quoteCurrency = InstrumentUtil.getQuoteCurrency(instrumentKey.getPair());
                    String baseCurrency = InstrumentUtil.getBaseCurrency(instrumentKey.getPair(), quoteCurrency);

                    if (ConfigurationConstants.SUPPORTED_QUOTE_CURRENCIES.contains(quoteCurrency)
                            && ConfigurationConstants.SUPPORTED_QUOTE_CURRENCIES.contains(baseCurrency)) { // multidex pair
                        processInstrument(instrumentKey, blockNumber, true);
                    }
                }

                @Override
                public void onUpdateSecondary(InstrumentKey instrumentKey, long blockNumber) {
                    if (!multidexCrossPairCache.containsKey(instrumentKey)) {
                        processInstrument(instrumentKey, blockNumber, false);
                    }
                }

                private void processInstrument(InstrumentKey instrumentKey, long blockNumber, boolean storeInCache) {
                    Instrument instrument = instrumentService.getInstrumentByKey(instrumentKey);

                    List<ClientSubscription> clientSubscriptionList = keyToSubscriptions.getOrDefault(instrumentKey, Collections.emptyList());

                    Set<Double> levelsToObtainForKey = new HashSet<>();
                    for (ClientSubscription clientSubscription : clientSubscriptionList){
                        levelsToObtainForKey.addAll(clientSubscription.getAmounts().get(instrumentKey));
                    }

                    Map<LevelItemKey, PriceResponse> priceResponseMap = new HashMap<>();
                    for (Double levelSize : levelsToObtainForKey) {
                        PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, levelSize);
                        LevelItemKey levelItemKey = new LevelItemKey(instrumentKey, levelSize);
                        if (priceResponse != null) {
                            priceResponseMap.putIfAbsent(levelItemKey, priceResponse);
                        }
                    }

                    for (ClientSubscription subItem : clientSubscriptionList) {
                        Set<Double> amounts = subItem.getAmounts().get(instrumentKey);
                        Map<Double, DexOfferLevel> levels = new TreeMap<>();
                        for (double amount : amounts) {
                            PriceResponse priceResponse = priceResponseMap.get(new LevelItemKey(instrumentKey, amount));
                            if (priceResponse != null) {
                                levels.put(amount, new DexOfferLevel(amount, priceResponse.getBidPrice(), priceResponse.getAskPrice(), priceResponse.getAskPath(),
                                        priceResponse.getBidPath()));
                            }
                        }

                        if (!CollectionUtils.isEmpty(levels)) {
                            DexOfferRT dexOfferRT = DexOfferRT.builder().dex(instrumentKey.getDex().toString())
                                    .time(NtpDateProvider.getAsLong())
                                    .pair(instrumentKey.getPair())
                                    .latestChangeBlockNumber(blockNumber)
                                    .offerLevels(levels)
                                    .build();

                            if (storeInCache) {
                                multidexCrossPairCache.put(instrumentKey, dexOfferRT);
                            }
                            sendDexOffer(subItem, dexOfferRT);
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
            for (Map.Entry<InstrumentKey, Set<Double>> entry : clientSubscription.getAmounts().entrySet()) {
                InstrumentKey iKey = entry.getKey();
                keyToSubscriptions.putIfAbsent(iKey, new ArrayList<>());
                keyToSubscriptions.get(iKey).add(clientSubscription);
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
        for (List<ClientSubscription> clientSubscriptions: keyToSubscriptions.values()) {
            clientSubscriptions.removeIf(clientSubscription -> clientSubscription.getSession().getId().equals(session.getId()));
        }

        sessionIdToSubscription.remove(session.getId());
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        int subscriptionItemAmount = 0;
        for (Map.Entry<InstrumentKey, List<ClientSubscription>> entry: keyToSubscriptions.entrySet()){
            InstrumentKey iKey = entry.getKey();
            Set<Double> amountsPerInstrument = new HashSet<>();
            for (ClientSubscription clientSubscription : entry.getValue()){
                amountsPerInstrument.addAll(clientSubscription.getAmounts().get(iKey));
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
        keyToSubscriptions.clear();
        sessionIdToSubscription.clear();
    }
}
