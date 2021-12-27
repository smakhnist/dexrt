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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.PostConstruct;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.component.RestCaller;
import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.exception.BlockchainNodesNotResponding;
import com.aa.dexrt.spring.property.ReloadableValue;
import com.aa.dexrt.util.RTServerUtil;
import com.aa.dexrt.util.StopWatch;
import com.aa.dexrt.util.ThreadUtil;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.client.config.CookieSpecs;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTFeedPublisher {
    @ReloadableValue("${httpClient.maxConnectionsPerRoute}")
    private int MAX_CONNECTION_PER_ROUTE;

    private final RestTemplateBuilder restTemplateBuilder;
    private final DexPriceCallerService dexPriceCallerService;
    private final HealthMonitor healthMonitor;

    private final Map<SubscriptionItem, Set<WebSocketSession>> sessionsMap = new ConcurrentHashMap<>();
    private final Map<String, Set<SubscriptionItem>> sessionIdToItems = new HashMap<>();
    private final Map<String, Boolean> sessionIdToBothBidAskFlag = new HashMap<>();

    private final ExecutorService onNewFeedResponseExecutor = Executors.newSingleThreadExecutor();
    private final Map<SubscriptionItem, DexPriceResponse> lastResponseCache = new ConcurrentHashMap<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();
    private RestCaller nodeSelectorRestCaller;
    private ExecutorService dexPriceCallerPool;
    private RestCaller dexPriceResCaller;
    private int prevPoolSize = -1;

    @Getter
    private boolean isAlive;

    @PostConstruct
    private void postConstruct() {
        nodeSelectorRestCaller = new RestCaller(restTemplateBuilder.build());
        start();
    }

    private class EngineRunnable implements Runnable {

        private static final int LOOP_ITERATION_MAX_TIME_SECONDS = 60;

        @Override
        public void run() {
            isRunning.set(true);
            int findActiveNodeAttempt = 0;
            while (isRunning.get()) {
                StopWatch iterationStopWatch = new StopWatch();

                String activeNodeEndpoint;
                try {
                    activeNodeEndpoint = dexPriceCallerService.getActiveNodeEndpoint(nodeSelectorRestCaller);
                    isAlive = true;
                    findActiveNodeAttempt = 0;
                } catch (BlockchainNodesNotResponding e) {
                    log.error(e.getMessage());
                    ++findActiveNodeAttempt;
                    if (isAlive && findActiveNodeAttempt > 30) { // > 30 sec
                        isAlive = false;
                        closeAllSessions();
                    }
                    ThreadUtil.safeSleep(1000L);
                    continue;
                }

                if (MAX_CONNECTION_PER_ROUTE != prevPoolSize) {
                    if (dexPriceCallerPool != null) {
                        dexPriceCallerPool.shutdown(); // shutdown prev thread pool
                    }
                    dexPriceCallerPool = Executors.newFixedThreadPool(MAX_CONNECTION_PER_ROUTE);
                    dexPriceResCaller = new RestCaller(buildDexPriceCallerRestTemplate(restTemplateBuilder, MAX_CONNECTION_PER_ROUTE));
                    prevPoolSize = MAX_CONNECTION_PER_ROUTE;
                }
                CountDownLatch countDownLatch = iterate(activeNodeEndpoint);

                try {
                    if (!countDownLatch.await(LOOP_ITERATION_MAX_TIME_SECONDS, TimeUnit.SECONDS)){
                        log.error("!!! For some reason iteration takes more than {} seconds. Remains {} uncompleted calls", LOOP_ITERATION_MAX_TIME_SECONDS, countDownLatch.getCount());
                    }
                } catch (InterruptedException e) {
                    log.error("InterruptedException", e);
                } finally {
                    long iterationTime = iterationStopWatch.stop();
                    healthMonitor.getCurrentFullIterationTime().set(iterationTime);
                    healthMonitor.getMaxFullIterationTime().accumulateAndGet(iterationTime, Math::max);
                    healthMonitor.getAvgFullIterationTime().accumulateAngGet(iterationTime);
                }
            }
            // close all sessions on engine stop()
            isAlive = false;
            closeAllSessions();
        }

        private CountDownLatch iterate(String activeNodeEndpoint) {
            // yes we need a new collection instance as map is mutable while we use CountDownLatch
            List<SubscriptionItem> subscriptionItems = new ArrayList<>(sessionsMap.keySet());
            CountDownLatch countDownLatch = new CountDownLatch(subscriptionItems.size());
            for (SubscriptionItem subscriptionItem : subscriptionItems) {
                dexPriceCallerPool.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            long currentConcurrentCallsAmount = healthMonitor.getCurrentConcurrentCallsAmount().incrementAndGet();
                            healthMonitor.getMaxConcurrentCallsAmount().accumulateAndGet(currentConcurrentCallsAmount, Math::max);
                            healthMonitor.getAvgConcurrentCallsAmount().accumulateAngGet(currentConcurrentCallsAmount);

                            StopWatch singleCallStopWatch = new StopWatch();
                            DexPriceResponse dexPriceResponse =
                                    dexPriceCallerService.call(dexPriceResCaller, activeNodeEndpoint, subscriptionItem.getTokenId(), subscriptionItem.getQuoteCurrencyTokenId(),
                                            subscriptionItem.getAmount(), subscriptionItem.isAsk(), subscriptionItem.getDexTokenId());
                            long singleCallTime = singleCallStopWatch.stop();
                            healthMonitor.getCurrentDexPriceAPICallTime().set(singleCallTime);
                            healthMonitor.getMaxDexPriceAPICallTime().accumulateAndGet(singleCallTime, Math::max);
                            healthMonitor.getAvgDexPriceAPICallTime().accumulateAngGet(singleCallTime);

                            if ("0".equals(dexPriceResponse.getError())) {
                                double prevPrice = Optional.ofNullable(lastResponseCache.get(subscriptionItem)).map(DexPriceResponse::getPrice).orElse(Double.NaN);
                                if (!Objects.equals(prevPrice, dexPriceResponse.getPrice())) { // if price has updated
                                    onNewFeedUpdate(subscriptionItem, dexPriceResponse);
                                }
                                lastResponseCache.put(subscriptionItem, dexPriceResponse);
                            } else {
                                healthMonitor.getErrorResponseAmount().incrementAndGet();
                                log.error("dexPriceResponse with error, {}. {}", subscriptionItem.getPair(), dexPriceResponse);
                                // todo better kafka log
                            }
                        } catch (Exception e){
                            healthMonitor.getErrorResponseAmount().incrementAndGet();
                            log.error("Error calling dexPriceCallerService", e);
                            // todo better kafka log
                        } finally {
                            healthMonitor.getCurrentConcurrentCallsAmount().decrementAndGet();
                            countDownLatch.countDown();
                        }
                    }
                });
            }
            return countDownLatch;
        }
    }

    public void start() {
        if (!isRunning.get()) {
            new Thread(new EngineRunnable()).start();
        } else {
            throw new UnsupportedOperationException("Dexrt engine is already running");
        }
    }

    public void stop() {
        isRunning.set(false);
    }

    public void addSession(List<SubscriptionItem> items, WebSocketSession session, boolean isBothBidAskRequest) {
        if (isRunning.get() && isAlive) { // do not accept new sessions if engine not running or isn't alive
            sessionIdToBothBidAskFlag.putIfAbsent(session.getId(), isBothBidAskRequest);
            sessionIdToItems.putIfAbsent(session.getId(), new HashSet<>());
            for (SubscriptionItem item : items) {
                sessionIdToItems.get(session.getId()).add(item);
                sessionsMap.putIfAbsent(item,
                        Collections.synchronizedSet(new HashSet<>()));  // yes synchronizedList is important. we iterating in respondToClients() in another thread
                sessionsMap.get(item).add(session);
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
            if (webSocketSessions.isEmpty()){
                sessionsMap.remove(subscriptionItem);
                lastResponseCache.remove(subscriptionItem);
            }
        }

        sessionIdToItems.remove(session.getId());
        sessionIdToBothBidAskFlag.remove(session.getId());
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        return RTFeedPublisherStats.builder()
                .activeSessions(sessionIdToItems.size())
                .subscriptionItems(sessionsMap.size())
                .build();
    }

    public RestTemplate buildDexPriceCallerRestTemplate(RestTemplateBuilder restTemplateBuilder, int poolSize) {
        RequestConfig requestConfig = RequestConfig.custom()
                .setCookieSpec(CookieSpecs.STANDARD)
                .setConnectTimeout(2000)
                .setConnectionRequestTimeout(2000)
                .setSocketTimeout(2000)
                .build();

        PoolingHttpClientConnectionManager poolingConnectionManager = new PoolingHttpClientConnectionManager();
        poolingConnectionManager.setMaxTotal(poolSize + 1); // who knows, lets +1.
        poolingConnectionManager.setDefaultMaxPerRoute(poolSize);

        CloseableHttpClient httpClient = HttpClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .setConnectionManager(poolingConnectionManager)
                .build();

        HttpComponentsClientHttpRequestFactory clientHttpRequestFactory = new HttpComponentsClientHttpRequestFactory();
        clientHttpRequestFactory.setHttpClient(httpClient);
        return restTemplateBuilder
                .requestFactory(() -> clientHttpRequestFactory)
                .build();
    }

    private void onNewFeedUpdate(SubscriptionItem subscriptionItem, DexPriceResponse dexPriceResponse) {
        onNewFeedResponseExecutor.execute(() -> respondToClients(subscriptionItem, dexPriceResponse));
    }

    private void respondToClients(SubscriptionItem subscriptionItem, DexPriceResponse feedItem) {
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
        synchronized (webSocketSessions) { // yes. while iterating we must synchronize with list being modified in removeSession() from another thread
            for (WebSocketSession session : webSocketSessions) {
                try {
                    respondToSession(subscriptionItem, feedItem, session);
                } catch (Exception e) {
                    log.error("Some exception raised: {}", e.getMessage());
                }
            }
        }
    }

    private void respondToSession(SubscriptionItem subscriptionItem, DexPriceResponse dexPriceResponse, WebSocketSession session) throws IOException {
        boolean isBothBidAsk = sessionIdToBothBidAskFlag.getOrDefault(session.getId(), false);
        Double lastOppositeDexPriceValue = null;
        if (isBothBidAsk){
            SubscriptionItem oppositeItem = SubscriptionItem.builder()
                                                .amount(subscriptionItem.getAmount())
                                                .pair(subscriptionItem.getPair())
                                                .quoteCurrencyTokenId(subscriptionItem.getQuoteCurrencyTokenId())
                                                .tokenId(subscriptionItem.getTokenId())
                                                .isAsk(!subscriptionItem.isAsk())
                                                .dexTokenId(subscriptionItem.getDexTokenId())
                                                .build();
            DexPriceResponse lastOppositeDexPriceResponse = lastResponseCache.get(oppositeItem);
            lastOppositeDexPriceValue = lastOppositeDexPriceResponse != null ? lastOppositeDexPriceResponse.getPrice() : null;
            if (lastOppositeDexPriceValue == null) { // for both bid / ask request we need to have bid and ask objects
                return;
            }
        }

        DexOfferRT dexOfferRT = DexOfferRT.builder()
                .pair(subscriptionItem.getPair())
                .ask(subscriptionItem.isAsk() ? dexPriceResponse.getPrice() : lastOppositeDexPriceValue)
                .bid(!subscriptionItem.isAsk() ? dexPriceResponse.getPrice() : lastOppositeDexPriceValue)
                .amount(subscriptionItem.getAmount())
                .time(dexPriceResponse.getApiResponseTime())
                .build();
        session.sendMessage(RTServerUtil.toTextMessage(dexOfferRT));
    }

    private void closeAllSessions() {
        Set<WebSocketSession> allSessions = new HashSet<>();
        for (Map.Entry<SubscriptionItem, Set<WebSocketSession>> entry: sessionsMap.entrySet()){
            allSessions.addAll(entry.getValue());
        }
        for (WebSocketSession session : allSessions) {
            try {
                session.close(CloseStatus.GOING_AWAY);
            } catch (IOException e) {
                log.warn("Unable to close active session {}", session.getId());
            }
        }
        sessionsMap.clear();
        lastResponseCache.clear();
        sessionIdToItems.clear();
        sessionIdToBothBidAskFlag.clear();
    }
}
