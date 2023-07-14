package com.aa.dexrt.service.price.service;

import com.aa.dexrt.api.DexOfferLevel;
import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.exception.BlockchainPriceServiceException;
import com.aa.dexrt.exception.BlockchainPriceServicePoolNotAvailable;
import com.aa.dexrt.repository.PoolsRepository;
import com.aa.dexrt.service.HealthMonitor;
import com.aa.dexrt.service.InstrumentService;
import com.aa.dexrt.service.TokenInfoService;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.blockchain.abi.QuoterV2Abi;
import com.aa.dexrt.service.blockchain.abi.providers.DexFactoryAbiProvider;
import com.aa.dexrt.service.blockchain.abi.providers.PoolAbiProvider;
import com.aa.dexrt.service.price.service.entities.DexPathItem;
import com.aa.dexrt.service.price.service.entities.Pool;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.price.service.entities.QuoterPriceMulticallRequest;
import com.aa.dexrt.util.ThreadUtil;
import com.aa.dexrt.util.Tuple;
import com.aa.ira.common.ntp.NtpDateProvider;
import com.google.common.collect.Lists;
import io.reactivex.Flowable;
import io.reactivex.disposables.Disposable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.util.encoders.Hex;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.DynamicArray;
import org.web3j.abi.datatypes.DynamicBytes;
import org.web3j.abi.datatypes.DynamicStruct;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.EthSyncing;
import org.web3j.protocol.rx.JsonRpc2_0Rx;
import org.web3j.tx.ClientTransactionManager;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.StaticGasProvider;
import org.web3j.utils.Async;
import org.web3j.utils.Numeric;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlockchainPriceService {
    private final static String MULTICALL_BSC_ADDRESS = "0x0dac71019adf1777ae19e813d11124158b1caab4";
    private final HealthMonitor healthMonitor;
    private Web3j web3j;

    @Value("${blockchain.price.max.requests.in.multicall}")
    private int MULTICALL_MAX_CALL_PER_REQUEST;
    @Value("${blockchain.price.max.len.route}")
    private int MAX_LEN_ROUTE;
    @Value("${blockchain.price.reload.pool.data.after.days}")
    private int RELOAD_POOL_AFTER_DAYS;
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

    @Value("${blockchain.price.threads.count}")
    private int THREADS_COUNT;

    @Value("${get.time.from.latest.block:false}")
    private boolean TIME_FROM_LATEST_BLOCK;
    private final InstrumentService instrumentService;
    private final QuoteCurrencyHelper quoteCurrencyHelper;
    private final TokenInfoService tokenInfoService;
    private DexFactoryAbiProvider factoryAbiProvider;
    private PoolAbiProvider poolAbiProvider;
    private final Map<Tuple<String, String>, List<List<String>>> pathCache = new ConcurrentHashMap<>();

    private final Map<Long, Pool> poolHashCodeToPool = new HashMap<>();
    private List<List<String>> generatedPathVariants;
    private final PoolsRepository poolsRepository;
    private IPriceUpdateListener priceUpdateListener = null;
    private long lastBlockNumber = 0;

    private List<TransactionManager> managersForThreads = new ArrayList<>();

    private ThreadPoolExecutor threadPoolExecutor;
    private long nodeCallsInCurrentBlock = 0;

    private Disposable disposable;



    @PostConstruct
    private void postConstruct() {
        web3j = Web3j.build(BlockchainUtils.getWeb3jService(NODE_URL, NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD));
        generatedPathVariants = BlockchainPriceServiceUtils.generatePaths(ConfigurationConstants.PRICE_ROUTE_COINS, MAX_LEN_ROUTE);
        Credentials credentials = Credentials.create(WALLET_PRIVATE_KEY);

        StaticGasProvider staticGasProvider = new StaticGasProvider(BigInteger.ZERO, BigInteger.ZERO);

        factoryAbiProvider = new DexFactoryAbiProvider(web3j, credentials, staticGasProvider);
        poolAbiProvider = new PoolAbiProvider(web3j, credentials, staticGasProvider);
    }

    public void stop() throws IOException {
        disposable.dispose();
        pathCache.clear();
        poolHashCodeToPool.clear();
        managersForThreads.clear();
        threadPoolExecutor.shutdown();
        priceUpdateListener = null;
    }

    public void start() {
        List<Instrument> instrumentsList = instrumentService.loadInstruments();

        List<Pool> pools = poolsRepository.findAll();
        for (Pool p : pools) {
            poolHashCodeToPool.put(p.getHash1(), p);
            poolHashCodeToPool.put(p.getHash2(), p);
        }

        for (Instrument instrument : instrumentsList) {
            for (DexInfo dexInfo : DexInfo.values()) {

                List<List<String>> paths = buildPaths(instrument.getQuoteCurrencyTokenId(), instrument.getPrimaryDexTokenId());

                for (List<String> path : paths) {
                    for (int i = 0; i < path.size() - 1; i++) {
                        for (int fee : dexInfo.getAvailableFees()) {
                            String tokenFrom = path.get(i);
                            String tokenTo = path.get(i + 1);
                            long poolHashCode1 = Pool.buildPoolHashCode(dexInfo.name(), tokenFrom, tokenTo, fee);
                            Pool pool = poolHashCodeToPool.get(poolHashCode1);

                            if (pool == null || pool.daysAfterLastChecking() >= RELOAD_POOL_AFTER_DAYS) {
                                try {
                                    String poolTokenId = factoryAbiProvider.get(dexInfo.getFactoryTokenId()).getPool(tokenFrom, tokenTo, BigInteger.valueOf(fee)).send();
                                    String currencyTokenId = ConfigurationConstants.PRICE_ROUTE_COINS.stream().anyMatch(tokenFrom::equalsIgnoreCase) ? tokenFrom : tokenTo;
                                    double currencyBalanceInUsd;
                                    boolean exists;

                                    if (!poolTokenId.equalsIgnoreCase("0x0000000000000000000000000000000000000000")) {
                                        BigInteger currencyBalanceWei = tokenInfoService.getCoinAbi(currencyTokenId).balanceOf(poolTokenId).send();
                                        double currencyBalance = BlockchainUtils.fromWei(currencyBalanceWei, tokenInfoService.getTokenInfo(currencyTokenId).getDecimals());
                                        currencyBalanceInUsd = currencyBalance * quoteCurrencyHelper.getQuoteCurrencyPrice(tokenInfoService.getTokenInfo(currencyTokenId).getSymbol());
                                        exists = true;
                                    } else {
                                        currencyBalanceInUsd = 0;
                                        exists = false;
                                    }

                                    pool = new Pool(dexInfo.name(), tokenFrom, tokenTo, poolTokenId, fee, exists, currencyBalanceInUsd);
                                    poolHashCodeToPool.put(pool.getHash1(), pool);
                                    poolHashCodeToPool.put(pool.getHash2(), pool);
                                    poolsRepository.save(pool);
                                }catch (Exception e) {
                                    throw new BlockchainPriceServiceException(String.format("Failed to get pool info %s", instrument.getPair()), e);
                                }
                            }

                        }

                    }
                }

            }
        }

        Credentials credentials = Credentials.create(WALLET_PRIVATE_KEY);

        for (int i = 0; i < THREADS_COUNT; i++) {
            Web3j web3j = Web3j.build(BlockchainUtils.getWeb3jService(NODE_URL, NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD));
            managersForThreads.add(new ClientTransactionManager(web3j, credentials.getAddress()));
            // for view progress
            if (i % 10 == 0) {
                log.info(String.format("%s nodes created", i));
            }
        }

        threadPoolExecutor = ThreadUtil.newFixedThreadPoolExposed(THREADS_COUNT);

        JsonRpc2_0Rx web3rx = new JsonRpc2_0Rx(web3j, Async.defaultExecutorService());
        Flowable<EthBlock> flowable = web3rx.blockFlowable(false, POLL_INTERVAL);
        disposable = flowable.subscribe(this::onBlock);

        log.info("Started");
    }


    private void onBlock(EthBlock ethBlock) {
        long newBlock = ethBlock.getBlock().getNumber().longValue();
        if (newBlock > lastBlockNumber) {
            healthMonitor.getDexTotalCallsPerBlock().add(nodeCallsInCurrentBlock);
            healthMonitor.getLastDexPriceServiceUpdateTime().set(NtpDateProvider.getAsLong());
            nodeCallsInCurrentBlock = 0;
            lastBlockNumber = newBlock;
            if (priceUpdateListener != null) {
                priceUpdateListener.onUpdate(lastBlockNumber);
            }

        }
    }

    public Map<DexPair, Map<Double, PriceResponse>> getPrices(Map<String, Set<Double>> pairsToAmount) {
        long start = System.currentTimeMillis();

        Map<DexPair, Map<Double, Tuple<List<QuoterPriceMulticallRequest>, List<QuoterPriceMulticallRequest>>>> requestsMap = new HashMap<>();

        List<QuoterPriceMulticallRequest> allRequests = new ArrayList<>();

        for(Map.Entry<String, Set<Double>> entry : pairsToAmount.entrySet()) {
            for (DexInfo dexInfo : DexInfo.values()) {
                DexPair dexPair = new DexPair(entry.getKey(), dexInfo);
                requestsMap.put(dexPair, new HashMap<>());

                Instrument instrument = instrumentService.getInstrumentByPair(dexPair.getPair());
                int decimalsFrom = tokenInfoService.getTokenInfo(instrument.getQuoteCurrencyTokenId()).getDecimals();

                for (Double amount : entry.getValue()) {
                    BigInteger amountWei = BlockchainUtils.toWei(amount, decimalsFrom);
                    double amountUsd = quoteCurrencyHelper.getQuoteCurrencyPrice(instrument.getQuoteCurrency()) * amount;
                    List<QuoterPriceMulticallRequest> askRequests = createAskRequests(instrument.getPrimaryDexTokenId(), instrument.getQuoteCurrencyTokenId(), amount, amountWei, amountUsd, dexPair);
                    List<QuoterPriceMulticallRequest> bidRequests = createBidRequests(instrument.getPrimaryDexTokenId(), instrument.getQuoteCurrencyTokenId(), amount, amountWei, amountUsd, dexPair);

                    requestsMap.get(dexPair).put(amount, new Tuple<>(bidRequests, askRequests));

                    allRequests.addAll(askRequests);
                    allRequests.addAll(bidRequests);
                }
            }
        }

        Map<QuoterPriceMulticallRequest, BigInteger> allResponses = sendPricesMulticall(allRequests);

        Map<DexPair, Map<Double, PriceResponse>> results = new HashMap<>();
        for (Map.Entry<DexPair, Map<Double, Tuple<List<QuoterPriceMulticallRequest>, List<QuoterPriceMulticallRequest>>>> entry : requestsMap.entrySet()) {
            DexPair dexPair = entry.getKey();
            results.put(dexPair, new HashMap<>());

            for (Map.Entry<Double, Tuple<List<QuoterPriceMulticallRequest>, List<QuoterPriceMulticallRequest>>> entryP : entry.getValue().entrySet()) {
                Tuple<List<QuoterPriceMulticallRequest>, List<QuoterPriceMulticallRequest>> bidAskRequests = entryP.getValue();
                List<QuoterPriceMulticallRequest> bidRequests = bidAskRequests.getV1();
                List<QuoterPriceMulticallRequest> askRequests = bidAskRequests.getV2();

                double amount = entryP.getKey();
                PriceResponse priceResponse = decodeMulticallPriceResponse(bidRequests, askRequests, allResponses, amount);
                results.get(dexPair).put(amount, priceResponse);
            }
        }

        long end = System.currentTimeMillis();
        healthMonitor.getGetPricesCallTimeMs().add(end - start);
        return results;
    }

    public PriceResponse getPrice(DexPair dexPair, double amount) {
        Instrument instrument = instrumentService.getInstrumentByPair(dexPair.getPair());
        int decimalsFrom = tokenInfoService.getTokenInfo(instrument.getQuoteCurrencyTokenId()).getDecimals();
        BigInteger amountWei = BlockchainUtils.toWei(amount, decimalsFrom);

        double amountUsd = quoteCurrencyHelper.getQuoteCurrencyPrice(instrument.getQuoteCurrency()) * amount;

        List<QuoterPriceMulticallRequest> askRequests = createAskRequests(instrument.getPrimaryDexTokenId(), instrument.getQuoteCurrencyTokenId(), amount, amountWei, amountUsd, dexPair);
        List<QuoterPriceMulticallRequest> bidRequests = createBidRequests(instrument.getPrimaryDexTokenId(), instrument.getQuoteCurrencyTokenId(), amount, amountWei, amountUsd, dexPair);

        List<QuoterPriceMulticallRequest> allRequests = new ArrayList<>();

        allRequests.addAll(askRequests);
        allRequests.addAll(bidRequests);

        Map<QuoterPriceMulticallRequest, BigInteger> allResponses = sendPricesMulticall(allRequests);

        return decodeMulticallPriceResponse(bidRequests, askRequests, allResponses, amount);
    }

    public void addPriceUpdateListener(IPriceUpdateListener priceUpdateListener) {
        this.priceUpdateListener = priceUpdateListener;
    }

    private List<QuoterPriceMulticallRequest> createBidRequests(String tokenId, String currencyTokenId, double amount, BigInteger amountWei, double amountUsd, DexPair dexPair) {
        int decimalsTo = tokenInfoService.getTokenInfo(tokenId).getDecimals();
        List<List<String>> bidPaths = buildPaths(currencyTokenId, tokenId);

        List<QuoterPriceMulticallRequest> requests = new ArrayList<>();

        for (List<String> path : bidPaths) {
            int feesLen = path.size() - 1;
            List<List<Integer>> feesCombinations = new ArrayList<>();
            BlockchainPriceServiceUtils.combinations(feesLen, feesLen, dexPair.getDex().getAvailableFees(), feesCombinations);
            for (List<Integer> fees : feesCombinations) {
                QuoterPriceMulticallRequest quoterPriceMulticallRequest = QuoterPriceMulticallRequest.builder()
                        .funcName(QuoterV2Abi.FUNC_QUOTEEXACTOUTPUT)
                        .dexPair(dexPair)
                        .fees(fees)
                        .amountWei(amountWei)
                        .amount(amount)
                        .amountUsd(amountUsd)
                        .path(path)
                        .decimalsTo(decimalsTo)
                        .tokenId(tokenId)
                        .currencyTokenId(currencyTokenId)
                        .build();
                requests.add(quoterPriceMulticallRequest);
            }
        }
        return requests;
    }

    private List<QuoterPriceMulticallRequest> createAskRequests(String tokenId, String currencyTokenId, double amount, BigInteger amountWei, double amountUsd, DexPair dexPair) {
        int decimalsTo = tokenInfoService.getTokenInfo(tokenId).getDecimals();
        List<List<String>> bidPaths = buildPaths(currencyTokenId, tokenId);

        List<QuoterPriceMulticallRequest> requests = new ArrayList<>();

        for (List<String> path : bidPaths) {
            int feesLen = path.size() - 1;
            List<List<Integer>> feesCombinations = new ArrayList<>();
            BlockchainPriceServiceUtils.combinations(feesLen, feesLen, dexPair.getDex().getAvailableFees(), feesCombinations);
            for (List<Integer> fees : feesCombinations) {
                QuoterPriceMulticallRequest quoterPriceMulticallRequest = QuoterPriceMulticallRequest.builder()
                        .funcName(QuoterV2Abi.FUNC_QUOTEEXACTINPUT)
                        .dexPair(dexPair)
                        .fees(fees)
                        .amountWei(amountWei)
                        .amountUsd(amountUsd)
                        .amount(amount)
                        .path(path)
                        .decimalsTo(decimalsTo)
                        .currencyTokenId(currencyTokenId)
                        .tokenId(tokenId)
                        .build();
                requests.add(quoterPriceMulticallRequest);
            }
        }
        return requests;
    }
    private DexOfferLevel decodeMultiCallBidResponse(List<QuoterPriceMulticallRequest> bidRequests, Map<QuoterPriceMulticallRequest, BigInteger> responses) {
        BigInteger bestAmountIn = BlockchainUtils.LARGE_BIG_INTEGER;
        QuoterPriceMulticallRequest bestPriceRequest = null;

        for (QuoterPriceMulticallRequest request : bidRequests) {
            BigInteger amountIn = responses.get(request);
            if (amountIn != null) {
                if (amountIn.compareTo(bestAmountIn) <= -1) {
                    bestAmountIn = amountIn;
                    bestPriceRequest = request;
                }
            }
        }
        if (bestPriceRequest == null) {
            return null;
        }

        double resultDouble = BlockchainUtils.fromWei(bestAmountIn, bestPriceRequest.getDecimalsTo());
        double price = bestPriceRequest.getAmount() / resultDouble;
        DexPathItem dexPathItem = new DexPathItem(bestPriceRequest.getDexPair(), bestPriceRequest.getTokenId() , bestPriceRequest.getCurrencyTokenId(), bestPriceRequest.getPath(), bestPriceRequest.getFees());
        return new DexOfferLevel(bestPriceRequest.getAmount(), price, Collections.singletonList(dexPathItem), lastBlockNumber);
    }

    private DexOfferLevel decodeMultiCallAskResponse(List<QuoterPriceMulticallRequest> askRequests, Map<QuoterPriceMulticallRequest, BigInteger> responses) {
        BigInteger bestAmountOut = BlockchainUtils.NEGATE_LARGE_BIG_INTEGER;
        QuoterPriceMulticallRequest bestPriceRequest = null;

        for (QuoterPriceMulticallRequest request : askRequests) {
            BigInteger amountOut = responses.get(request);
            if (amountOut != null) {
                if (amountOut.compareTo(bestAmountOut) >= 1) {
                    bestAmountOut = amountOut;
                    bestPriceRequest = request;
                }
            }
        }
        if (bestPriceRequest == null) {
            return null;
        }

        double resultDouble = BlockchainUtils.fromWei(bestAmountOut, bestPriceRequest.getDecimalsTo());
        double price = 1.0 / resultDouble * bestPriceRequest.getAmount();
        DexPathItem dexPathItem = new DexPathItem(bestPriceRequest.getDexPair(), bestPriceRequest.getTokenId(), bestPriceRequest.getCurrencyTokenId(), bestPriceRequest.getPath(), bestPriceRequest.getFees());
        return new DexOfferLevel(bestPriceRequest.getAmount(), price, Collections.singletonList(dexPathItem), lastBlockNumber);
    }

    private PriceResponse decodeMulticallPriceResponse(List<QuoterPriceMulticallRequest> bidRequests, List<QuoterPriceMulticallRequest> askRequests, Map<QuoterPriceMulticallRequest, BigInteger> responses, double amount) {
        DexOfferLevel bestAskPriceResponse = decodeMultiCallAskResponse(askRequests, responses);

        DexOfferLevel bestBidPriceResponse = decodeMultiCallAskResponse(bidRequests, responses);

        return PriceResponse.builder()
                .bidPrice(bestBidPriceResponse)
                .askPrice(bestAskPriceResponse)
                .amount(amount)
                .build();
    }


    public DexOfferLevel bestBidPrice(String tokenId, String currencyTokenId, double amount, BigInteger amountWei, DexPair dexPair) {
        long start = System.currentTimeMillis();
        double amountUsd = quoteCurrencyHelper.getQuoteCurrencyPrice(tokenInfoService.getTokenInfo(currencyTokenId).getSymbol()) * amount;
        List<QuoterPriceMulticallRequest> bidRequests = createBidRequests(tokenId, currencyTokenId, amount, amountWei, amountUsd, dexPair);
        Map<QuoterPriceMulticallRequest, BigInteger> responses = sendPricesMulticall(bidRequests);

        long end = System.currentTimeMillis();
        healthMonitor.getGetBidAskPriceCallTimeMs().add(end - start);

        return decodeMultiCallBidResponse(bidRequests, responses);
    }

    public DexOfferLevel bestAskPrice(String tokenId, String currencyTokenId, double amount, BigInteger amountWei, DexPair dexPair) {
        long start = System.currentTimeMillis();
        double amountUsd = quoteCurrencyHelper.getQuoteCurrencyPrice(tokenInfoService.getTokenInfo(currencyTokenId).getSymbol()) * amount;
        List<QuoterPriceMulticallRequest> askRequests = createAskRequests(tokenId, currencyTokenId, amount, amountWei, amountUsd, dexPair);
        Map<QuoterPriceMulticallRequest, BigInteger> responses = sendPricesMulticall(askRequests);

        long end = System.currentTimeMillis();
        healthMonitor.getGetBidAskPriceCallTimeMs().add(end - start);

        return decodeMultiCallAskResponse(askRequests, responses);
    }

    private Map<QuoterPriceMulticallRequest, BigInteger> sendPricesMulticall(List<QuoterPriceMulticallRequest> requests) {
        List<List<QuoterPriceMulticallRequest>> requestsList = Lists.partition(requests, MULTICALL_MAX_CALL_PER_REQUEST);
        healthMonitor.getDexCallsFromMulticall().add(requestsList.size());
        Map<QuoterPriceMulticallRequest, BigInteger> responses = new HashMap<>();

        CountDownLatch countDownLatch = new CountDownLatch(requestsList.size());

        for (List<QuoterPriceMulticallRequest> batchRequests : requestsList) {
            threadPoolExecutor.execute(() -> {
                responses.putAll(sendPricesMulticallBatch(batchRequests, managersForThreads.get(ThreadUtil.getThreadNumber() - 1)));
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            throw new RuntimeException("Interrupted during wait", e);
        }
        return responses;
    }

    private Map<QuoterPriceMulticallRequest, BigInteger> sendPricesMulticallBatch(List<QuoterPriceMulticallRequest> requests, TransactionManager transactionManager) {
        assert requests.size() <= MULTICALL_MAX_CALL_PER_REQUEST;

        // Some requests may be dropped because no paths will be found for them.
        List<QuoterPriceMulticallRequest> filteredRequests = new ArrayList<>();

        List<Call> calls = new ArrayList<>();
        for (QuoterPriceMulticallRequest quoterPriceMulticallRequest : requests) {
            String packedPath;
            try {
                packedPath = getPackedPath(quoterPriceMulticallRequest.getFees(), quoterPriceMulticallRequest.getPath(), quoterPriceMulticallRequest.getDexPair().getDex(), quoterPriceMulticallRequest.getAmountUsd());
            } catch (BlockchainPriceServicePoolNotAvailable e) {
                // skip request
                continue;
            }
            Function function = new Function(
                    quoterPriceMulticallRequest.getFuncName(),
                    Arrays.asList(new org.web3j.abi.datatypes.DynamicBytes(Numeric.hexStringToByteArray(packedPath)),
                            new Uint256(quoterPriceMulticallRequest.getAmountWei())),
                    Collections.<TypeReference<?>>emptyList());

            Call call = new Call(new Address(quoterPriceMulticallRequest.getDexPair().getDex().getQuoterTokenId()), new DynamicBytes(Hex.decode((FunctionEncoder.encode(function).substring(2).getBytes()))));
            calls.add(call);
            filteredRequests.add(quoterPriceMulticallRequest);
        }

        try {
            Function aggregate = new Function(
                    "aggregate",
                    Arrays.asList(new org.web3j.abi.datatypes.DynamicArray<>(Call.class, calls)),
                    Collections.emptyList());
            String encodeFunctionDataOfMulticall = FunctionEncoder.encode(aggregate);
            long startTime = System.currentTimeMillis();
            String response = transactionManager.sendCall(MULTICALL_BSC_ADDRESS, encodeFunctionDataOfMulticall, DefaultBlockParameterName.LATEST);
            nodeCallsInCurrentBlock++;
            long totalTime = System.currentTimeMillis() - startTime;

            healthMonitor.getNodeCallTimeMs().add(totalTime);


            List resp = FunctionReturnDecoder.decode(response, Arrays.asList(TypeReference.makeTypeReference("bytes[]")));
            DynamicArray dynamicArray = (DynamicArray) resp.get(0);
            List<DynamicBytes> responseBytes = dynamicArray.getValue();
            assert responseBytes.size() == filteredRequests.size();

            Map<QuoterPriceMulticallRequest, BigInteger> responses = new HashMap<>();
            for (int i = 0; i < responseBytes.size(); i++) {
                try {
                    List singleResp = FunctionReturnDecoder.decode(Numeric.toHexString(responseBytes.get(i).getValue()), Arrays.asList(TypeReference.makeTypeReference("uint256"),
                            TypeReference.makeTypeReference("uint160[]"),
                            TypeReference.makeTypeReference("uint32[]"),
                            TypeReference.makeTypeReference("uint256")));

                    responses.put(filteredRequests.get(i), ((Uint256) singleResp.get(0)).getValue());
                } catch (Exception e) {
                    // This is ok. If there is not enough liquidity to get  price, then the request will fail with no data
                    responses.put(filteredRequests.get(i), null);
                }
            }

            return responses;

        } catch (Exception e) {
            log.error("Exception during call request", e);
            return new HashMap<>();
        }
    }

    private String getPackedPath(List<Integer> fees, List<String> path, DexInfo dexInfo, double amountUsd) throws BlockchainPriceServicePoolNotAvailable {
        StringBuilder packed = new StringBuilder();
        if (fees.size() + 1 != path.size()) {
            throw new IllegalArgumentException(String.format("Size of fees must be less than one than the size of path. Fees size:%s Path size:%s", fees.size(), path.size()));
        }

        packed.append(Numeric.cleanHexPrefix(path.get(0)));

        for (int i = 0; i < path.size() - 1; i++) {
            String from = path.get(i);
            int fee = fees.get(i);
            String to = path.get(i + 1);

            Pool pool = poolHashCodeToPool.get(Pool.buildPoolHashCode(dexInfo.name(), from, to, fee));
            if (pool == null || !pool.isExists()) {
                throw new BlockchainPriceServicePoolNotAvailable("Pool in path is not exists");
            }

            if (pool.getCurrencyBalanceInUsd() <= amountUsd) {
                throw new BlockchainPriceServicePoolNotAvailable("Not enough pool balance");
            }

            packed.append(Numeric.toHexStringNoPrefixZeroPadded( BigInteger.valueOf(fee), 6));
            packed.append(Numeric.cleanHexPrefix(to));
        }
        return Numeric.prependHexPrefix(packed.toString());
    }

    private List<List<String>> buildPaths(String tokenFrom, String tokenTo) {
        List<List<String>> cacheValue;
        Tuple<String, String> tuple = new Tuple<>(tokenFrom, tokenTo);
        if ((cacheValue = pathCache.get(tuple)) == null) {
            List<List<String>> result = new ArrayList<>();
            // add direct path
            result.add(Arrays.asList(tokenFrom, tokenTo));

            for (List<String> generatedPath : generatedPathVariants) {
                // get paths without target coins and add from and to addresses
                if (!generatedPath.contains(tokenFrom) && !generatedPath.contains(tokenTo)) {
                    List<String> path = new ArrayList<>();
                    path.add(tokenFrom);
                    path.addAll(generatedPath);
                    path.add(tokenTo);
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
            nodeCallsInCurrentBlock++;
        } catch (Exception e) {
            return false;
        }

        EthSyncing.Result syncResult = ethSyncing.getResult();
        if (syncResult.isSyncing()) {
            EthSyncing.Syncing syncing = (EthSyncing.Syncing) syncResult;
            long highestBlock = Numeric.decodeQuantity(syncing.getHighestBlock()).longValue();
            long currentBlock = Numeric.decodeQuantity(syncing.getCurrentBlock()).longValue();

            long toSync = highestBlock - currentBlock;
            return toSync <= 0;
        } else {
            return true;
        }
    }


    public static class Call extends DynamicStruct {
        public String target;

        public byte[] callData;

        public Call(String target, byte[] callData) {
            super(new org.web3j.abi.datatypes.Address(160, target),
                    new org.web3j.abi.datatypes.DynamicBytes(callData));
            this.target = target;
            this.callData = callData;
        }

        public Call(Address target, DynamicBytes callData) {
            super(target, callData);
            this.target = target.getValue();
            this.callData = callData.getValue();
        }
    }

}
