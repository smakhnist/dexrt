package com.aa.dexrt.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.domain.PoolSizeOptimizationJob;
import com.aa.dexrt.domain.PoolSizeOptimizationResult;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.blockchain.BlockchainPriceService;
import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;
import com.aa.dexrt.spring.property.ReloadableValue;
import com.aa.dexrt.util.RTServerUtil;
import com.aa.dexrt.util.StopWatch;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.ira.common.DecimalUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

@Slf4j
@Component
@RequiredArgsConstructor
public class RTFeedPublisher {
    @ReloadableValue("${dexrt.engine.poolSize}")
    private int ENGINE_POOL_SIZE;

    private final HealthMonitor healthMonitor;
    private final PoolSizeOptimizationService poolSizeOptimizationService;

    private final BlockchainPriceService blockchainPriceService;

    private final Map<String, WebSocketSession> clientToSessionMap = new HashMap<>();
    private final Map<SubscriptionItem, Set<WebSocketSession>> sessionsMap = new ConcurrentHashMap<>();
    private final Map<String, Set<SubscriptionItem>> sessionIdToItems = new HashMap<>();

    private final ExecutorService onNewFeedResponseExecutor = Executors.newSingleThreadExecutor();
    private final Map<SubscriptionItem, DexPriceResponse> lastResponseCache = new ConcurrentHashMap<>();

    private final AtomicBoolean isRunning = new AtomicBoolean();
    private ExecutorService dexPriceCallerPool;
    private int currPoolSize = 0;
    private PoolSizeOptimizationJob activeOptimizationJob;
    private final AtomicBoolean doStopOptimization = new AtomicBoolean();

    @Getter
    private boolean isAlive;

    private class EngineRunnable implements Runnable {

        private static final int LOOP_ITERATION_MAX_TIME_SECONDS = 60;

        @Override
        public void run() {
            isRunning.set(true);
            int aliveCheckAttempt = 0;
            while (isRunning.get()) {
                StopWatch iterationStopWatch = new StopWatch();

                if (blockchainPriceService.isAlive()) {
                    isAlive = true;
                    if (aliveCheckAttempt > 0) {
                        log.info("Node alive now");
                    }
                    aliveCheckAttempt = 0;
                } else {
                    if (aliveCheckAttempt <= 0) {
                        log.warn("Node isn't alive");
                    }
                    ++aliveCheckAttempt;
                    if (isAlive && aliveCheckAttempt > 300) { // > 30 sec
                        isAlive = false;
                        log.info("Closing all {} active sessions", sessionIdToItems.size());
                        closeAllSessions();
                    }
                    ThreadUtil.safeSleep(100L);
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
                        log.info("PoolSizeOptimizationJob has been commenced. Temporary changing pool from {} to {}", ENGINE_POOL_SIZE, optimizationPoolSize);
                        instantiateThreadPoolAndRestCaller(optimizationPoolSize);
                        activeOptimizationJob.setStatus(PoolSizeOptimizationJob.Status.IN_PROGRESS);
                        poolSizeOptimizationService.save(activeOptimizationJob);
                    } else if (ENGINE_POOL_SIZE != currPoolSize) {
                        log.info("ENGINE_POOL_SIZE has changed from {} to {}", currPoolSize, ENGINE_POOL_SIZE);
                        instantiateThreadPoolAndRestCaller(ENGINE_POOL_SIZE);
                    }
                }

                // yes we need a new collection instance as map is mutable while we use CountDownLatch
                List<SubscriptionItem> subscriptionItems = new ArrayList<>(sessionsMap.keySet());

                if (!subscriptionItems.isEmpty()) {
                    CountDownLatch countDownLatch = new CountDownLatch(subscriptionItems.size());
                    AtomicInteger iterationExceptionsCounter = new AtomicInteger();
                    iterate(subscriptionItems, countDownLatch, iterationExceptionsCounter);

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
                currPoolSize = newPoolSize;
            }
        }

        private void iterate(List<SubscriptionItem> subscriptionItems, CountDownLatch countDownLatch, AtomicInteger iterationExceptionsCounter) {
            for (SubscriptionItem subscriptionItem : subscriptionItems) {
                dexPriceCallerPool.execute(() -> {
                    try {
                        long currentConcurrentCallsAmount = healthMonitor.getCurrentConcurrentCallsAmount().incrementAndGet();
                        healthMonitor.getMaxConcurrentCallsAmount().accumulateAndGet(currentConcurrentCallsAmount, Math::max);
                        healthMonitor.getAvgConcurrentCallsAmount().accumulateAngGet(currentConcurrentCallsAmount);

                        StopWatch singleCallStopWatch = new StopWatch();
                        try {
                            DexPriceResponse dexPriceResponse = blockchainPriceService.getPrice(subscriptionItem.getTokenId(),
                                    subscriptionItem.getQuoteCurrencyTokenId(),
                                    subscriptionItem.getAmount(), 0, subscriptionItem.getDexTokenId());


                            Optional<DexPriceResponse> prevResponseOptional = Optional.ofNullable(lastResponseCache.get(subscriptionItem));
                            double prevAskPrice = prevResponseOptional.map(DexPriceResponse::getAskPrice).orElse(Double.NaN);
                            double prevBidPrice = prevResponseOptional.map(DexPriceResponse::getBidPrice).orElse(Double.NaN);
                            if (!DecimalUtils.eq(prevAskPrice, dexPriceResponse.getAskPrice()) || !DecimalUtils.eq(prevBidPrice, dexPriceResponse.getBidPrice())) { // if price has updated
                                onNewFeedUpdate(subscriptionItem, dexPriceResponse);
                            }

                            lastResponseCache.put(subscriptionItem, dexPriceResponse);

                        } catch (Exception e) {
                            healthMonitor.getErrorResponseAmount().incrementAndGet();
                            log.error("dexPriceResponse with error, {}. {}", subscriptionItem.getPair(), e);
                            // todo better kafka log
                        }

                        long singleCallTime = singleCallStopWatch.stop();
                        healthMonitor.getCurrentDexPriceAPICallTime().set(singleCallTime);
                        healthMonitor.getMaxDexPriceAPICallTime().accumulateAndGet(singleCallTime, Math::max);
                        healthMonitor.getAvgDexPriceAPICallTime().accumulateAngGet(singleCallTime);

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

    public void addSession(List<SubscriptionItem> items, WebSocketSession session, String clientId) {
        if (isRunning.get() && isAlive) { // do not accept new sessions if engine not running or isn't alive
            WebSocketSession existingSession = clientToSessionMap.get(clientId);
            if (existingSession  != null) {
                log.warn(String.format("Session for client id %s already exists. Close old session", clientId));
                removeSession(existingSession);
            }

            sessionIdToItems.putIfAbsent(session.getId(), new HashSet<>());
            clientToSessionMap.put(clientId, session);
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
        clientToSessionMap.values().remove(session);
    }

    public RTFeedPublisherStats getRTFeedPublisherStats() {
        return RTFeedPublisherStats.builder()
                .activeSessions(sessionIdToItems.size())
                .subscriptionItems(sessionsMap.size())
                .currentPoolSize(currPoolSize)
                .build();
    }

    private void onNewFeedUpdate(SubscriptionItem subscriptionItem, DexPriceResponse dexPriceResponse) {
        onNewFeedResponseExecutor.execute(() -> respondToClients(subscriptionItem, dexPriceResponse));
    }

    private void respondToClients(SubscriptionItem subscriptionItem, DexPriceResponse feedItem) {
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(subscriptionItem, Collections.emptySet());
        synchronized (webSocketSessions) { // yes. while iterating we must synchronize with list being modified in removeSession() from another thread
            for (WebSocketSession session : webSocketSessions) {
                if (!session.isOpen()) {
                    log.info("SESSION NOT OPEN");
                }
                try {
                    respondToSession(subscriptionItem, feedItem, session);
                } catch (Exception e) {
                    log.error("Some exception raised: {}", e.getMessage(), e);
                }
            }
        }
    }

    private void respondToSession(SubscriptionItem subscriptionItem, DexPriceResponse dexPriceResponse, WebSocketSession session) throws IOException {
        DexOfferRT dexOfferRT = DexOfferRT.builder()
                .pair(subscriptionItem.getPair())
                .dex(subscriptionItem.getDex())
                .ask(dexPriceResponse.getAskPrice())
                .bid(dexPriceResponse.getBidPrice())
                .amount(subscriptionItem.getAmount())
                .time(dexPriceResponse.getTime())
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
            } catch (Exception e) {
                log.warn("Unable to close active session {}", session.getId());
            }
        }
        sessionsMap.clear();
        lastResponseCache.clear();
        sessionIdToItems.clear();
    }
}
