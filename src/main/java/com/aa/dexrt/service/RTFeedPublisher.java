package com.aa.dexrt.service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.Principal;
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
import java.util.concurrent.atomic.AtomicInteger;
import javax.annotation.PostConstruct;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.component.RestCaller;
import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.domain.PoolSizeOptimizationJob;
import com.aa.dexrt.domain.PoolSizeOptimizationResult;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.blockchain.BlockchainPriceService;
import com.aa.dexrt.service.exception.BlockchainNodesNotResponding;
import com.aa.dexrt.spring.property.ReloadableValue;
import com.aa.dexrt.util.RTServerUtil;
import com.aa.dexrt.util.StopWatch;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.ira.common.DecimalUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.client.config.CookieSpecs;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketExtension;
import org.springframework.web.socket.WebSocketMessage;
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
    private final PoolSizeOptimizationService poolSizeOptimizationService;

    private final BlockchainPriceService blockchainPriceService;

    private final Map<SubscriptionItem, Set<WebSocketSession>> sessionsMap = new ConcurrentHashMap<>();
    private final Map<String, Set<SubscriptionItem>> sessionIdToItems = new HashMap<>();

    private final ExecutorService onNewFeedResponseExecutor = Executors.newSingleThreadExecutor();
    private final Map<SubscriptionItem, DexPriceResponse> lastResponseCache = new ConcurrentHashMap<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();
    private RestCaller nodeSelectorRestCaller;
    private ExecutorService dexPriceCallerPool;
    private RestCaller dexPriceRestCaller;
    private int currPoolSize = 0;
    private PoolSizeOptimizationJob activeOptimizationJob;
    private final AtomicBoolean doStopOptimization = new AtomicBoolean();

    @Getter
    private boolean isAlive;

    @PostConstruct
    private void postConstruct() {
        nodeSelectorRestCaller = new RestCaller(restTemplateBuilder.build());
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

                if (activeOptimizationJob != null) {
                    if (doStopOptimization.get()) {
                        activeOptimizationJob.setStatus(PoolSizeOptimizationJob.Status.STOPPED);
                        setOptimizationStatistics(activeOptimizationJob.getPoolSizeOptimizationResult());
                        poolSizeOptimizationService.save(activeOptimizationJob);
                        log.info("PoolSizeOptimizationJob of pool size {} has been stopped", activeOptimizationJob.getPoolSize());
                        activeOptimizationJob = null;
                        doStopOptimization.set(false);
                    }
                }

                if (activeOptimizationJob == null) { // you may not change poolSize during active optimization
                    Optional<PoolSizeOptimizationJob> poolSizeOptimizationJobOptional = poolSizeOptimizationService.peakPendingJob();
                    if (poolSizeOptimizationJobOptional.isPresent()) {
                        activeOptimizationJob = poolSizeOptimizationJobOptional.get();
                        PoolSizeOptimizationResult poolSizeOptimizationResult = new PoolSizeOptimizationResult(sessionsMap.size());
                        poolSizeOptimizationResult.setExecutionTime(new ArrayList<>());
                        activeOptimizationJob.setPoolSizeOptimizationResult(poolSizeOptimizationResult);

                        int optimizationPoolSize = activeOptimizationJob.getPoolSize();
                        log.info("PoolSizeOptimizationJob has been commenced. Temporary changing pool from {} to {}", MAX_CONNECTION_PER_ROUTE, optimizationPoolSize);
                        instantiateThreadPoolAndRestCaller(optimizationPoolSize);
                        activeOptimizationJob.setStatus(PoolSizeOptimizationJob.Status.IN_PROGRESS);
                        poolSizeOptimizationService.save(activeOptimizationJob);
                    } else if (MAX_CONNECTION_PER_ROUTE != currPoolSize) {
                        log.info("MAX_CONNECTION_PER_ROUTE has changed from {} to {}", currPoolSize, MAX_CONNECTION_PER_ROUTE);
                        instantiateThreadPoolAndRestCaller(MAX_CONNECTION_PER_ROUTE);
                    }
                }

                // yes we need a new collection instance as map is mutable while we use CountDownLatch
                List<SubscriptionItem> subscriptionItems = new ArrayList<>(sessionsMap.keySet());


                /// to del
//                WebSocketSession webSocketSession = new WebSocketSession() {
//                    @Override
//                    public String getId() {
//                        return "444";
//                    }
//
//                    @Override
//                    public URI getUri() {
//                        return null;
//                    }
//
//                    @Override
//                    public HttpHeaders getHandshakeHeaders() {
//                        return null;
//                    }
//
//                    @Override
//                    public Map<String, Object> getAttributes() {
//                        return null;
//                    }
//
//                    @Override
//                    public Principal getPrincipal() {
//                        return null;
//                    }
//
//                    @Override
//                    public InetSocketAddress getLocalAddress() {
//                        return null;
//                    }
//
//                    @Override
//                    public InetSocketAddress getRemoteAddress() {
//                        return null;
//                    }
//
//                    @Override
//                    public String getAcceptedProtocol() {
//                        return null;
//                    }
//
//                    @Override
//                    public void setTextMessageSizeLimit(int i) {
//
//                    }
//
//                    @Override
//                    public int getTextMessageSizeLimit() {
//                        return 0;
//                    }
//
//                    @Override
//                    public void setBinaryMessageSizeLimit(int i) {
//
//                    }
//
//                    @Override
//                    public int getBinaryMessageSizeLimit() {
//                        return 0;
//                    }
//
//                    @Override
//                    public List<WebSocketExtension> getExtensions() {
//                        return null;
//                    }
//
//                    @Override
//                    public void sendMessage(WebSocketMessage<?> webSocketMessage) throws IOException {
//
//                    }
//
//                    @Override
//                    public boolean isOpen() {
//                        return false;
//                    }
//
//                    @Override
//                    public void close() throws IOException {
//
//                    }
//
//                    @Override
//                    public void close(CloseStatus closeStatus) throws IOException {
//
//                    }
//                };
//
//                SubscriptionItem subscriptionItem = new SubscriptionItem("DOTBNB", "0x7083609fCE4d1d8Dc0C979AAb8c869Ea2C873402", 0.1, "0xbb4cdb9cbd36b01bd1cbaebf2de08d9173bc095c", "0x10ED43C718714eb63d5aA57B78B54704E256024E");
//                addSession(Collections.singletonList(subscriptionItem), webSocketSession);

                //////

                if (!subscriptionItems.isEmpty()) {
                    CountDownLatch countDownLatch = new CountDownLatch(subscriptionItems.size());
                    AtomicInteger iterationExceptionsCounter = new AtomicInteger();
                    iterate(activeNodeEndpoint, subscriptionItems, countDownLatch, iterationExceptionsCounter);

                    try {
                        if (!countDownLatch.await(LOOP_ITERATION_MAX_TIME_SECONDS, TimeUnit.SECONDS)) {
                            log.error("!!! For some reason iteration takes more than {} seconds. Remains {} uncompleted calls", LOOP_ITERATION_MAX_TIME_SECONDS,
                                    countDownLatch.getCount());
                        }
                    } catch (InterruptedException e) {
                        log.error("InterruptedException", e);
                    } finally {
                        long iterationTime = iterationStopWatch.stop();
                        healthMonitor.getCurrentFullIterationTime().set(iterationTime);
                        healthMonitor.getMaxFullIterationTime().accumulateAndGet(iterationTime, Math::max);
                        healthMonitor.getAvgFullIterationTime().accumulateAngGet(iterationTime);

                        updateActiveOptimizationJobIfAny(subscriptionItems.size(), iterationExceptionsCounter, iterationTime);
                    }
                }
            }
            // close all sessions on engine stop()
            isAlive = false;
            closeAllSessions();
        }

        private void instantiateThreadPoolAndRestCaller(int newPoolSize) {
            if (currPoolSize != newPoolSize) {
                if (dexPriceCallerPool != null) {
                    dexPriceCallerPool.shutdown(); // shutdown prev thread pool
                }
                dexPriceCallerPool = Executors.newFixedThreadPool(newPoolSize);
                dexPriceRestCaller = new RestCaller(buildDexPriceCallerRestTemplate(restTemplateBuilder, newPoolSize));
                currPoolSize = newPoolSize;
            }
        }

        private void iterate(String activeNodeEndpoint, List<SubscriptionItem> subscriptionItems, CountDownLatch countDownLatch, AtomicInteger iterationExceptionsCounter) {
            for (SubscriptionItem subscriptionItem : subscriptionItems) {
                dexPriceCallerPool.execute(() -> {
                    try {
                        long currentConcurrentCallsAmount = healthMonitor.getCurrentConcurrentCallsAmount().incrementAndGet();
                        healthMonitor.getMaxConcurrentCallsAmount().accumulateAndGet(currentConcurrentCallsAmount, Math::max);
                        healthMonitor.getAvgConcurrentCallsAmount().accumulateAngGet(currentConcurrentCallsAmount);

                        StopWatch singleCallStopWatch = new StopWatch();
                        DexPriceResponse dexPriceResponse = blockchainPriceService.getPrice(subscriptionItem.getTokenId(),
                                subscriptionItem.getQuoteCurrencyTokenId(),
                                subscriptionItem.getAmount(), 0, subscriptionItem.getDexTokenId());

                        long singleCallTime = singleCallStopWatch.stop();
                        healthMonitor.getCurrentDexPriceAPICallTime().set(singleCallTime);
                        healthMonitor.getMaxDexPriceAPICallTime().accumulateAndGet(singleCallTime, Math::max);
                        healthMonitor.getAvgDexPriceAPICallTime().accumulateAngGet(singleCallTime);

                        if ("0".equals(dexPriceResponse.getError())) {
                            Optional<DexPriceResponse> prevResponseOptional = Optional.ofNullable(lastResponseCache.get(subscriptionItem));
                            double prevAskPrice = prevResponseOptional.map(DexPriceResponse::getAskPrice).orElse(Double.NaN);
                            double prevBidPrice = prevResponseOptional.map(DexPriceResponse::getBidPrice).orElse(Double.NaN);
                            if (!DecimalUtils.eq(prevAskPrice, dexPriceResponse.getAskPrice()) || !DecimalUtils.eq(prevBidPrice, dexPriceResponse.getBidPrice())) { // if price has updated
                                onNewFeedUpdate(subscriptionItem, dexPriceResponse);
                            }
                            lastResponseCache.put(subscriptionItem, dexPriceResponse);
                        } else {
                            healthMonitor.getErrorResponseAmount().incrementAndGet();
                            log.error("dexPriceResponse with error, {}. {}", subscriptionItem.getPair(), dexPriceResponse);
                            // todo better kafka log
                        }
                    } catch (Exception e) {
                        healthMonitor.getCallExceptionAmount().incrementAndGet();
                        iterationExceptionsCounter.incrementAndGet();
                        log.error("Error calling dexPriceCallerService", e);
                        // todo better kafka log
                    } finally {
                        healthMonitor.getCurrentConcurrentCallsAmount().decrementAndGet();
                        countDownLatch.countDown();
                    }
                });
            }
        }

        private void updateActiveOptimizationJobIfAny(int subscriptionItemsSize, AtomicInteger iterationExceptionsCounter, long iterationTime) {
            if (activeOptimizationJob != null){
                PoolSizeOptimizationResult poolSizeOptimizationResult = activeOptimizationJob.getPoolSizeOptimizationResult();
                List<Long> executionTime = poolSizeOptimizationResult.getExecutionTime();
                executionTime.add(iterationTime);
                poolSizeOptimizationResult.setMaxItemsAmount(Math.max(poolSizeOptimizationResult.getMaxItemsAmount(), subscriptionItemsSize));
                poolSizeOptimizationResult.setMinItemsAmount(Math.max(poolSizeOptimizationResult.getMinItemsAmount(), subscriptionItemsSize));
                poolSizeOptimizationResult.setCallExceptionAmount(poolSizeOptimizationResult.getCallExceptionAmount() + iterationExceptionsCounter.get());
                if (executionTime.size() >= activeOptimizationJob.getIterationsAmount()){
                    activeOptimizationJob.setStatus(PoolSizeOptimizationJob.Status.FINISHED);
                    setOptimizationStatistics(activeOptimizationJob.getPoolSizeOptimizationResult());
                    poolSizeOptimizationService.save(activeOptimizationJob);
                    log.info("PoolSizeOptimizationJob of pool size {} has been finished", activeOptimizationJob.getPoolSize());
                    activeOptimizationJob = null; // setting it to null
                    doStopOptimization.set(false);
                }
            }
        }

        private void setOptimizationStatistics(PoolSizeOptimizationResult poolSizeOptimizationResult) {
            poolSizeOptimizationResult.setMaxTime(poolSizeOptimizationResult.getExecutionTime().stream().mapToLong(Long::longValue).max().orElse(0));
            poolSizeOptimizationResult.setMinTime(poolSizeOptimizationResult.getExecutionTime().stream().mapToLong(Long::longValue).min().orElse(0));
            poolSizeOptimizationResult.setAverageTime((long)poolSizeOptimizationResult.getExecutionTime().stream().mapToLong(Long::longValue).average().orElse(0.0));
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

    public boolean stopActiveOptimization() {
        if (activeOptimizationJob != null) {
            doStopOptimization.set(true);
            return true;
        } else {
            return false;
        }
    }

    public void addSession(List<SubscriptionItem> items, WebSocketSession session) {
        if (isRunning.get() && isAlive) { // do not accept new sessions if engine not running or isn't alive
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
            if (webSocketSessions.isEmpty()) {
                sessionsMap.remove(subscriptionItem);
                lastResponseCache.remove(subscriptionItem);
            }
        }

        sessionIdToItems.remove(session.getId());
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        return RTFeedPublisherStats.builder()
                .activeSessions(sessionIdToItems.size())
                .subscriptionItems(sessionsMap.size())
                .currentPoolSize(currPoolSize)
                .build();
    }

    public RestTemplate buildDexPriceCallerRestTemplate(RestTemplateBuilder restTemplateBuilder, int poolSize) {
        RequestConfig requestConfig = RequestConfig.custom()
                .setCookieSpec(CookieSpecs.STANDARD)
                .setConnectTimeout(1000)
                .setConnectionRequestTimeout(1000)
                .setSocketTimeout(1000)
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
        SubscriptionItem oppositeItem = SubscriptionItem.builder()
                .amount(subscriptionItem.getAmount())
                .pair(subscriptionItem.getPair())
                .quoteCurrencyTokenId(subscriptionItem.getQuoteCurrencyTokenId())
                .tokenId(subscriptionItem.getTokenId())
                .dexTokenId(subscriptionItem.getDexTokenId())
                .build();
        DexPriceResponse lastOppositeDexPriceResponse = lastResponseCache.get(oppositeItem);

        DexOfferRT dexOfferRT = DexOfferRT.builder()
                .pair(subscriptionItem.getPair())
                .ask(lastOppositeDexPriceResponse.getAskPrice())
                .bid(lastOppositeDexPriceResponse.getBidPrice())
                .amount(subscriptionItem.getAmount())
                .time(dexPriceResponse.getApiResponseTime())
                .build();
        session.sendMessage(RTServerUtil.toTextMessage(dexOfferRT));
    }

    private void closeAllSessions() {
        Set<WebSocketSession> allSessions = new HashSet<>();
        for (Map.Entry<SubscriptionItem, Set<WebSocketSession>> entry : sessionsMap.entrySet()) {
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
    }
}
