package com.aa.dexrt.service.price.service;

import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;
import javax.annotation.PostConstruct;

import com.aa.dexrt.api.DexOfferLevel;
import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.DexCommissions;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.domain.DexPairInfo;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.exception.BlockchainPriceServiceException;
import com.aa.dexrt.repository.DexPairsInfoRepository;
import com.aa.dexrt.service.InstrumentService;
import com.aa.dexrt.service.TokenInfoService;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.blockchain.abi.PairAbi;
import com.aa.dexrt.service.blockchain.abi.providers.FactoryAbiProvider;
import com.aa.dexrt.service.blockchain.abi.providers.PairAbiProvider;
import com.aa.dexrt.service.commissions.DexCommissionsAdjusterProvider;
import com.aa.dexrt.service.price.service.entities.DexPathItem;
import com.aa.dexrt.service.price.service.entities.Pair;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.price.service.entities.Reserves;
import com.aa.dexrt.service.price.service.web3j.CustomLogFilter;
import com.aa.dexrt.util.StopWatch2;
import com.aa.dexrt.util.StringWHV;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.dexrt.util.Tuple;
import com.aa.dexrt.service.HealthMonitor;
import com.aa.ira.common.ntp.NtpDateProvider;
import com.google.common.collect.Lists;
import io.reactivex.BackpressureStrategy;
import io.reactivex.Flowable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.EventValues;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.filters.LogFilter;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.EthSyncing;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.tx.Contract;
import org.web3j.tx.gas.StaticGasProvider;
import org.web3j.utils.Async;
import org.web3j.utils.Numeric;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlockchainPriceService {

    private final static int MAX_LEN_ROUTE = 1;

    private final static int MAX_UNSYNCED_BLOCKS = 0;

    private final HealthMonitor healthMonitor;
    private Web3j web3j;

    @Value("${blockchain.node.url}")
    private String NODE_URL;

    @Value("${blockchain.node.authorization.login}")
    private String NODE_AUTHORIZATION_LOGIN;

    @Value("${blockchain.node.authorization.password}")
    private String NODE_AUTHORIZATION_PASSWORD;

    @Value("${blockchain.node.wallet.private.key}")
    private String WALLET_PRIVATE_KEY;

    @Value("${blockchain.price.check_is_alive}")
    private boolean CHECK_IS_ALIVE;

    @Value("${blockchain.price.poll.interval}")
    private long POLL_INTERVAL;

    @Value("${blockchain.price.block.from:}")
    private Long PRICE_BLOCK_FROM;

    @Value("${blockchain.price.block.to:}")
    private Long PRICE_BLOCK_TO;

    @Value("${get.time.from.latest.block:false}")
    private boolean TIME_FROM_LATEST_BLOCK;

    @Value("${binarb.dex.price.executor.pool.size:2}")
    private int DEX_PRICE_EXECUTOR_POOL_SIZE;

    private final InstrumentService instrumentService;
    private final TokenInfoService tokenInfoService;

    private final DexPairsInfoRepository dexPairsInfoRepository;
    private final DexCommissionsAdjusterProvider dexCommissionsAdjusterProvider;

    private IPriceUpdateListener priceUpdateListener;

    private FactoryAbiProvider factoryAbiProvider;
    private final Map<Long, Pair> pairHashCodeToPair = new HashMap<>();
    private final Map<String, Pair> pairTokenIdToPair = new HashMap<>();
    private final Map<DexPair, Set<Pair>> dexPairToPairs = new HashMap<>();
    private final Set<DexPair> notSupportedInstruments = new HashSet<>();
    private final Map<Long, DexCommissions> pairHashCodeToCommissions = new HashMap<>();
    private final Map<String, DexCommissions> pairIdToCommissions = new HashMap<>();

    private final Set<DexPair> instrumentsUpdated = new HashSet<>();

    private ThreadPoolExecutor executorService;

    private String syncEventHash;

    private long lastUpdateTime;

    private long lastBlockNumber;

    private LogFilter filter;

    private List<List<String>> generatedPathVariants;
    private final Map<Tuple<String, String>, List<List<StringWHV>>> pathCache = new ConcurrentHashMap<>();

    @PostConstruct
    private void postConstruct() {
        web3j = Web3j.build(BlockchainUtils.getWeb3jService(NODE_URL, NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD));
        executorService = ThreadUtil.newFixedThreadPoolExposed(DEX_PRICE_EXECUTOR_POOL_SIZE);
        generatedPathVariants = BlockchainPriceServiceUtils.generatePaths(ConfigurationConstants.PRICE_ROUTE_COINS, MAX_LEN_ROUTE);

        Credentials credentials = Credentials.create(WALLET_PRIVATE_KEY);
        // for getting price we don't need gas
        StaticGasProvider staticGasProvider = new StaticGasProvider(BigInteger.ZERO, BigInteger.ZERO);

        factoryAbiProvider = new FactoryAbiProvider(web3j, credentials, staticGasProvider);
        syncEventHash = EventEncoder.encode(PairAbi.SYNC_EVENT);
    }

    public void stop() throws IOException {
        filter.cancel();
        pairHashCodeToPair.clear();
        pairTokenIdToPair.clear();
        dexPairToPairs.clear();
        notSupportedInstruments.clear();
        pathCache.clear();
    }

    public void start() {
        List<Instrument> instrumentsList = instrumentService.loadInstruments();
        int count = 0;
        DefaultBlockParameter blockFrom;
        DefaultBlockParameter blockTo;

        // for prod it must be latest blocks

        if (PRICE_BLOCK_FROM != null && PRICE_BLOCK_TO != null) {
            log.warn("filter run from {} block to {}", PRICE_BLOCK_FROM, PRICE_BLOCK_TO);
            blockFrom = DefaultBlockParameter.valueOf(BigInteger.valueOf(PRICE_BLOCK_FROM));
            blockTo = DefaultBlockParameter.valueOf(BigInteger.valueOf(PRICE_BLOCK_TO));
        } else {
            blockFrom = DefaultBlockParameterName.LATEST;
            blockTo = DefaultBlockParameterName.LATEST;
        }

        List<String> addresses = new ArrayList<>();

        List<DexPairInfo> dexPairInfos = dexPairsInfoRepository.findAll();
        Map<String, DexPairInfo> dexPairInfosMap = dexPairInfos.stream().collect(Collectors.toMap(
                DexPairInfo::getTokenId,
                dexPairtokenId -> dexPairtokenId));

        for (Instrument instrument : instrumentsList) {
            for (DexInfo dexInfo : DexInfo.values()) {
                String factoryId = dexInfo.getFactoryContractTokenId();

                List<List<StringWHV>> paths = buildPaths(instrument.getQuoteCurrencyTokenId(), instrument.getPrimaryDexTokenId());
                DexPair dexPair = new DexPair(instrument.getPair(), dexInfo);
                dexPairToPairs.put(dexPair, new HashSet<>());

                for (List<StringWHV> path : paths) {
                    for (int i = 0; i < path.size() - 1; i++) {

                        StringWHV tokenFrom = path.get(i);
                        StringWHV tokenTo = path.get(i + 1);

                        long pairHashCode1 = Pair.buildPairHashCode(dexInfo.name(), tokenFrom.getLowerHash(), tokenTo.getLowerHash());
                        long pairHashCode2 = Pair.buildPairHashCode(dexInfo.name(), tokenTo.getLowerHash(), tokenFrom.getLowerHash());

                        if (!pairHashCodeToPair.containsKey(pairHashCode1) || !pairHashCodeToPair.containsKey(pairHashCode2)) {
                            try {
                                String pairTokenId = BlockchainPriceServiceUtils.pairFor(tokenFrom.getS(), tokenTo.getS(), dexInfo).toLowerCase();
                                DexPairInfo dexPairInfo = dexPairInfosMap.get(pairTokenId);
                                if (dexPairInfo != null && !dexPairInfo.isExists()) {
                                    continue;
                                } else if (dexPairInfo == null) {
                                    // check is this pair exists
                                    String blockchainPairTokenId = factoryAbiProvider.get(factoryId).getPair(tokenFrom.getS(), tokenTo.getS()).send();
                                    List<String> sortedTokens = BlockchainPriceServiceUtils.sortTokens(tokenFrom.getS(), tokenTo.getS());
                                    dexPairInfo = new DexPairInfo();
                                    dexPairInfo.setTokenId(pairTokenId);
                                    dexPairInfo.setToken0(sortedTokens.get(0));
                                    dexPairInfo.setToken1(sortedTokens.get(1));
                                    dexPairInfosMap.put(pairTokenId, dexPairInfo);

                                    if (blockchainPairTokenId.equalsIgnoreCase(pairTokenId)) {
                                        dexPairInfo.setExists(true);
                                        dexPairsInfoRepository.save(dexPairInfo);
                                    } else {
                                        dexPairInfo.setExists(false);
                                        dexPairsInfoRepository.save(dexPairInfo);
                                        continue;
                                    }
                                }

                                Pair pair = new Pair(dexInfo.name(), dexPairInfo.getToken0(), dexPairInfo.getToken1());

                                pairHashCodeToPair.put(pairHashCode1, pair);
                                pairHashCodeToPair.put(pairHashCode2, pair);

                                pairTokenIdToPair.put(pairTokenId, pair);

                                dexPairToPairs.get(dexPair).add(pair);

                                DexCommissions dexCommissions = dexCommissionsAdjusterProvider.getCommissionsCalculator(dexInfo).adjustDexCommissions(dexInfo.getDexInfoDefaultCommissions(), pairTokenId);

                                pairHashCodeToCommissions.put(pairHashCode1, dexCommissions);
                                pairHashCodeToCommissions.put(pairHashCode2, dexCommissions);
                                pairIdToCommissions.put(Keys.toChecksumAddress(pairTokenId), dexCommissions);

                                addresses.add(pairTokenId);
                            } catch (Exception e) {
                                throw new BlockchainPriceServiceException(String.format("Failed to get pair info %s", instrument.getPair()), e);
                            }
                        } else {
                            dexPairToPairs.get(dexPair).add(pairHashCodeToPair.get(pairHashCode1));
                        }
                    }
                }

                if (!isHavePairsForInstrument(dexPair, paths)) {
                    notSupportedInstruments.add(dexPair);
                }
            }
            count++;
            log.info("Got addresses for {} of {} instruments", count, instrumentsList.size());
        }

        if (!addresses.isEmpty()) {
            EthFilter ethFilter = new EthFilter(blockFrom, blockTo, addresses).addSingleTopic(EventEncoder.encode(PairAbi.SYNC_EVENT));

            Flowable<Log> flowable = Flowable.create(
                    subscriber -> {
                        filter = new CustomLogFilter(web3j, subscriber::onNext, ethFilter, this::onProcessed);
                        filter.run(Async.defaultExecutorService(), POLL_INTERVAL);
                    },
                    BackpressureStrategy.BUFFER);

            flowable.subscribe(this::onLog);

            log.info("Service started. Filter created with {} addresses. {} instruments marked as unsupported", addresses.size(), notSupportedInstruments.size());
        }
    }

    private boolean isHavePairsForInstrument(DexPair dexPair, List<List<StringWHV>> paths) {
        // Checking that at least one path is available for instrument
        for (List<StringWHV> path : paths) {
            boolean pathExists = false;
            for (int i = 0; i < path.size() - 1; i++) {
                StringWHV tokenFrom = path.get(i);
                StringWHV tokenTo = path.get(i + 1);
                long pairIdHashCode = Pair.buildPairHashCode(dexPair.getDex().name(), tokenFrom.getLowerHash(), tokenTo.getLowerHash());
                Pair pair = pairHashCodeToPair.get(pairIdHashCode);
                if (!dexPairToPairs.get(dexPair).contains(pair)) {
                    pathExists = false;
                    break;
                } else {
                    pathExists = true;
                }
            }

            if (pathExists) {
                return true;
            }
        }
        return false;
    }

    private void onProcessed() {
        if (priceUpdateListener != null && (!CHECK_IS_ALIVE || isAlive())) {
            List<List<DexPair>> chunks;
            List<DexPair> allUpdated = new ArrayList<>(instrumentsUpdated);
            synchronized (instrumentsUpdated) {
                List<DexPair> listCopy = new ArrayList<>(instrumentsUpdated); // yes it's important to make copy
                int partitionSize = Math.max(listCopy.size() / (DEX_PRICE_EXECUTOR_POOL_SIZE - 1), 1);
                chunks = Lists.partition(listCopy, partitionSize);
                instrumentsUpdated.clear();
            }

            updatePrices(chunks, allUpdated);
        }
    }

    private void updatePrices(List<List<DexPair>> chunks, List<DexPair> allUpdated) {
        CountDownLatch countDownLatch = new CountDownLatch(chunks.size());
        StopWatch2 cacheTimeStopWatch = new StopWatch2();
        for (List<DexPair> chunk : chunks) {
            executorService.submit(new Runnable() {
                @Override
                public void run() {
                    try {
                        chunk.forEach(instrumentKey -> priceUpdateListener.onUpdate(instrumentKey));
                    } catch (Throwable e) {
                        log.error("Error onProcessed():", e);
                    } finally {
                        countDownLatch.countDown();
                    }
                }
            });
        }
        try {
            countDownLatch.await();
            priceUpdateListener.onUpdateCompleted(allUpdated, lastBlockNumber);
            healthMonitor.getDexQuotesCallTotalTime().add(cacheTimeStopWatch.stop());
        } catch (InterruptedException e) {
            log.error("Interrupted exception: ", e);
        }
    }

    private void onLog(Log eventLog) {
        try {
            String eventHash = eventLog.getTopics().get(0);
            if (eventHash.equals(syncEventHash)) {
                Pair pair = pairTokenIdToPair.get(eventLog.getAddress());
                EventValues eventValues = Contract.staticExtractEventParameters(PairAbi.SYNC_EVENT, eventLog);
                BigInteger reserve0 = (BigInteger) eventValues.getNonIndexedValues().get(0).getValue();
                BigInteger reserve1 = (BigInteger) eventValues.getNonIndexedValues().get(1).getValue();
                onSync(pair, reserve0, reserve1, eventLog.getBlockNumber());
            }
            if (TIME_FROM_LATEST_BLOCK) {
                // for debug
                EthBlock ethBlock = web3j.ethGetBlockByHash(eventLog.getBlockHash(), false).send();
                long timestamp = ethBlock.getBlock().getTimestamp().longValue();
                lastUpdateTime = timestamp * 1000;
            } else {
                lastUpdateTime = NtpDateProvider.getAsLong();
            }
            lastBlockNumber = eventLog.getBlockNumber().longValueExact();
            healthMonitor.getLastDexPriceServiceUpdateTime().set(lastUpdateTime);
        } catch (Exception e) {
            log.error("Failed process log", e);
        }
    }

    private void onSync(Pair pair, BigInteger reserve0, BigInteger reserve1, BigInteger blockNumber) {
        pair.getReserves().setReserve0(reserve0);
        pair.getReserves().setReserve1(reserve1);
        pair.setUpdateBlockNumber(blockNumber);
        for (Map.Entry<DexPair, Set<Pair>> entry : dexPairToPairs.entrySet()) {
            if (entry.getValue().contains(pair)) {
                synchronized (instrumentsUpdated) {
                    instrumentsUpdated.add(entry.getKey());
                }
            }
        }
    }


    public PriceResponse getPrice(DexPair dexPair, double amount) {
        if (!notSupportedInstruments.contains(dexPair)) {
            Instrument instrument = instrumentService.getInstrumentByPair(dexPair.getPair());
            int decimalsFrom = tokenInfoService.getTokenInfo(instrument.getQuoteCurrencyTokenId()).getDecimals();
            BigInteger amountWei = BlockchainUtils.toWei(amount, decimalsFrom);

            DexOfferLevel bestAskPriceResponse = bestAskPrice(instrument.getPrimaryDexTokenId(), instrument.getQuoteCurrencyTokenId(), amount, amountWei, dexPair);

            DexOfferLevel bestBidPriceResponse = bestBidPrice(instrument.getPrimaryDexTokenId(), instrument.getQuoteCurrencyTokenId(), amount, amountWei, dexPair);

            return PriceResponse.builder()
                    .bidPrice(bestBidPriceResponse)
                    .askPrice(bestAskPriceResponse)
                    .amount(amount)
                    .build();
        } else {
            return null;
        }
    }

    public void addPriceUpdateListener(IPriceUpdateListener priceUpdateListener) {
        this.priceUpdateListener = priceUpdateListener;
    }

    public Map<String, DexCommissions> getCommissionsMap() {
        return pairIdToCommissions;
    }

    public DexOfferLevel bestBidPrice(String tokenId, String currencyTokenId, double amount, BigInteger amountWei, DexPair dexPair) {
        int decimalsTo = tokenInfoService.getTokenInfo(tokenId).getDecimals();

        List<List<StringWHV>> bidPaths = buildPaths(tokenId, currencyTokenId);

        BigInteger bestAmountIn = BlockchainUtils.LARGE_BIG_INTEGER;
        List<StringWHV> bestPath = null;

        for (List<StringWHV> path : bidPaths) {
            try {
                BigInteger[] resultWei = getAmountsIn(amountWei, dexPair.getDex(), path);
                // We looking for the lowest amountIn. This will correspond to the best price.
                // But the amountIn must be positive
                if (resultWei == null || resultWei[0].compareTo(BigInteger.ZERO) <= 0) {
                    continue;
                }
                BigInteger amountIn = resultWei[0];
                if (amountIn.compareTo(bestAmountIn) <= -1) {
                    bestAmountIn = amountIn;
                    bestPath = path;
                }
            }catch (Exception e) {
                log.error("Error during get price for {} in {}", tokenId, currencyTokenId, e);
            }
        }

        if (bestPath == null) {
            return null;
        }
        double resultDouble = BlockchainUtils.fromWei(bestAmountIn, decimalsTo);
        double price = 1.0 / resultDouble * amount;

        List<String> bestPathAsStr = bestPath.stream().map(StringWHV::getS).collect(Collectors.toList());
        DexPathItem dexPathItem = new DexPathItem(dexPair, tokenId, currencyTokenId, bestPathAsStr);

        return new DexOfferLevel(amount, price, Collections.singletonList(dexPathItem), lastBlockNumber);
    }

    public DexOfferLevel bestAskPrice(String tokenId, String currencyTokenId, double amount, BigInteger amountWei, DexPair dexPair) {
        int decimalsTo = tokenInfoService.getTokenInfo(tokenId).getDecimals();

        List<List<StringWHV>> askPaths = buildPaths(currencyTokenId, tokenId);

        BigInteger bestAmountOut = BlockchainUtils.NEGATE_LARGE_BIG_INTEGER;
        List<StringWHV> bestPath = null;

        for (List<StringWHV> path : askPaths) {
            try {
                BigInteger[] resultArrayWei = getAmountsOut(amountWei, dexPair.getDex(), path);
                if (resultArrayWei == null) {
                    continue;
                }
                BigInteger resultWei = resultArrayWei[resultArrayWei.length - 1];

                if (resultWei.compareTo(bestAmountOut) >= 1) {
                    bestAmountOut = resultWei;
                    bestPath = path;
                }
            } catch (Exception e) {
                log.error("Error during get price for {} in {}", tokenId, currencyTokenId, e);
            }
        }

        if (bestPath == null) {
            return null;
        }
        double amountOut = BlockchainUtils.fromWei(bestAmountOut, decimalsTo);
        double price = 1.0 / amountOut * amount;

        List<String> bestPathAsStr = bestPath.stream().map(StringWHV::getS).collect(Collectors.toList());
        DexPathItem dexPathItem = new DexPathItem(dexPair, currencyTokenId, tokenId, bestPathAsStr);

        return new DexOfferLevel(amount, price, Collections.singletonList(dexPathItem), lastBlockNumber);
    }

    private List<Pair> getPairsForPath(List<StringWHV> path, DexInfo dexInfo) {
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < path.size() - 1; i++) {
            StringWHV tokenFrom = path.get(i);
            StringWHV tokenTo = path.get(i + 1);

            long pairHashCode = Pair.buildPairHashCode(dexInfo.name(), tokenFrom.getLowerHash(), tokenTo.getLowerHash());
            pairs.add(pairHashCodeToPair.get(pairHashCode));
        }
        return pairs;
    }

    private List<List<StringWHV>> buildPaths(String tokenFrom, String tokenTo) {
        List<List<StringWHV>> cacheValue;
        Tuple<String, String> tuple = new Tuple<>(tokenFrom, tokenTo);
        if ((cacheValue = pathCache.get(tuple)) == null) {
            List<List<StringWHV>> result = new ArrayList<>();
            // add direct path
            result.add(Arrays.asList(new StringWHV(tokenFrom), new StringWHV(tokenTo)));

            for (List<String> constPathVariant : generatedPathVariants) {
                // get paths without target coins and add from and to addresses
                if (!constPathVariant.contains(tokenFrom) && !constPathVariant.contains(tokenTo)) {
                    List<StringWHV> path = constPathVariant.stream().map(StringWHV::new).collect(Collectors.toList());
                    path.add(0, new StringWHV(tokenFrom));
                    path.add(new StringWHV(tokenTo));
                    result.add(path);
                }
            }
            pathCache.put(tuple, result);
            return result;
        } else {
            return cacheValue;
        }
    }

    public boolean isAlive() {
        EthSyncing ethSyncing;
        try {
            ethSyncing = this.web3j.ethSyncing().send();
        } catch (Exception e) {
            return false;
        }


        EthSyncing.Result syncResult = ethSyncing.getResult();
        if (syncResult.isSyncing()) {
            EthSyncing.Syncing syncing = (EthSyncing.Syncing) syncResult;
            long highestBlock = Numeric.decodeQuantity(syncing.getHighestBlock()).longValue();
            long currentBlock = Numeric.decodeQuantity(syncing.getCurrentBlock()).longValue();

            long toSync = highestBlock - currentBlock;
            return toSync <= MAX_UNSYNCED_BLOCKS;
        } else {
            return true;
        }
    }

    // functions from dex contract

    private BigInteger[] getAmountsOut(BigInteger weiAmountIn, DexInfo dexInfo, List<StringWHV> path) {
        if (path.size() < 2) {
            return null;
            //throw new BlockchainPriceServiceException("INVALID_PATH");
        }

        BigInteger[] amounts = new BigInteger[path.size()];
        amounts[0] = weiAmountIn;
        for (int i = 0; i < path.size() - 1; i++) {
            StringWHV token0 = path.get(i);
            StringWHV token1 = path.get(i + 1);
            Reserves reserves = getReserves(dexInfo, token0, token1);
            if (reserves == null) {
                return null;
                // throw new BlockchainCalculatePriceException("Pair not exists");
            }
            long pairHash = Pair.buildPairHashCode(dexInfo.name(), token0.getLowerHash(), token1.getLowerHash());
            DexCommissions dexCommissions = pairHashCodeToCommissions.get(pairHash);
            BigInteger amountOut = getAmountOut(amounts[i], dexCommissions, reserves.getReserve0(), reserves.getReserve1());
            if (amountOut == null) {
                return null;
            }
            amounts[i + 1] = amountOut;
        }
        return amounts;
    }


    private BigInteger getAmountOut(BigInteger weiAmountIn, DexCommissions dexCommissions, BigInteger reserveIn, BigInteger reserveOut) {
        if (weiAmountIn.compareTo(BigInteger.ZERO) <= 0) {
            return null;
            // throw new BlockchainCalculatePriceException("INSUFFICIENT_INPUT_AMOUNT");
        }

        if (reserveIn.compareTo(BigInteger.ZERO) <= 0 || reserveOut.compareTo(BigInteger.ZERO) <= 0) {
            return null;
            // throw new BlockchainCalculatePriceException("INSUFFICIENT_LIQUIDITY");
        }

        BigInteger amountInWithFee = weiAmountIn.multiply(BigInteger.valueOf(dexCommissions.getDexFeeValue()));
        BigInteger numerator = amountInWithFee.multiply(reserveOut);
        BigInteger denominator = reserveIn.multiply(BigInteger.valueOf(dexCommissions.getDexFeeBase())).add(amountInWithFee);
        return numerator.divide(denominator);
    }

    private BigInteger[] getAmountsIn(BigInteger weiAmountOut, DexInfo dexInfo, List<StringWHV> path) {
        if (path.size() < 2) {
            return null;
            // throw new BlockchainCalculatePriceException("INVALID_PATH");
        }

        BigInteger[] amounts = new BigInteger[path.size()];
        amounts[path.size() - 1] = weiAmountOut;
        for (int i = path.size() - 1; i > 0; i--) {
            StringWHV token0 = path.get(i - 1);
            StringWHV token1 = path.get(i);
            Reserves reserves = getReserves(dexInfo, token0, token1);
            if (reserves == null) {
                return null;
                // throw new BlockchainCalculatePriceException("Pair not exists");
            }
            long pairHash = Pair.buildPairHashCode(dexInfo.name(), token0.getLowerHash(), token1.getLowerHash());
            DexCommissions dexCommissions = pairHashCodeToCommissions.get(pairHash);
            BigInteger amountIn = getAmountIn(amounts[i], dexCommissions, reserves.getReserve0(), reserves.getReserve1());
            if (amountIn == null) {
                return null;
            }
            amounts[i - 1] = amountIn;
        }
        return amounts;
    }


    private BigInteger getAmountIn(BigInteger weiAmountOut, DexCommissions dexCommissions, BigInteger reserveIn, BigInteger reserveOut) {
        if (weiAmountOut.compareTo(BigInteger.ZERO) <= 0) {
            return null;
            // throw new BlockchainCalculatePriceException("INSUFFICIENT_OUTPUT_AMOUNT");
        }

        if (reserveIn.compareTo(BigInteger.ZERO) <= 0 || reserveOut.compareTo(BigInteger.ZERO) <= 0) {
            return null;
            // throw new BlockchainCalculatePriceException("INSUFFICIENT_LIQUIDITY");
        }

        BigInteger numerator = reserveIn.multiply(weiAmountOut).multiply(BigInteger.valueOf(dexCommissions.getDexFeeBase()));
        BigInteger denominator = reserveOut.subtract(weiAmountOut).multiply(BigInteger.valueOf(dexCommissions.getDexFeeValue()));
        return numerator.divide(denominator).add(BigInteger.ONE);
    }


    private Reserves getReserves(DexInfo dexInfo, StringWHV tokenA, StringWHV tokenB) {
        long pairHashCode = Pair.buildPairHashCode(dexInfo.name(), tokenA.getLowerHash(), tokenB.getLowerHash());
        Pair pair = pairHashCodeToPair.get(pairHashCode);
        if (pair != null) {
            Reserves reserves = pair.getReserves();
            return tokenA.getLowerHash() == pair.getToken0LowerHash() ? reserves : new Reserves(reserves.getReserve1(), reserves.getReserve0());
        } else {
            return null;
        }
    }
}
