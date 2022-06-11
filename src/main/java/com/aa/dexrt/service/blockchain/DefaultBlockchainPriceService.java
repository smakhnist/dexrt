package com.aa.dexrt.service.blockchain;

import java.math.BigInteger;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.PostConstruct;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.service.blockchain.abi.CoinAbi;
import com.aa.dexrt.service.blockchain.entity.BestPriceResponse;
import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;
import com.aa.dexrt.service.exception.BlockchainDataRetrievalException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.util.Base64Utils;
import org.springframework.util.StringUtils;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.Web3jService;
import org.web3j.protocol.core.methods.response.EthSyncing;
import org.web3j.protocol.http.HttpService;
import org.web3j.protocol.websocket.WebSocketClient;
import org.web3j.protocol.websocket.WebSocketService;
import org.web3j.tx.gas.StaticGasProvider;
import org.web3j.utils.Numeric;

@Service
@Profile("!local-stub")
@RequiredArgsConstructor
@Slf4j
@Deprecated
public class DefaultBlockchainPriceService implements BlockchainPriceService {

    private final static int MAX_LEN_ROUTE = 1;

    private final static int WEBSOCKET_RECONNECT_TIMEOUT_SECONDS = 5;

    private final static int MAX_UNSYNCED_BLOCKS = 10;

    private DexAbiProvider dexAbiProvider;
    private Credentials credentials;
    private StaticGasProvider staticGasProvider;
    private Web3j web3j;
    private final Map<String, Integer> decimalsMap = new ConcurrentHashMap<>();

    @Value("${blockchain.node.url}")
    private String NODE_URL;

    @Value("${blockchain.node.authorization.login}")
    private String NODE_AUTHORIZATION_LOGIN;

    @Value("${blockchain.node.authorization.password}")
    private String NODE_AUTHORIZATION_PASSWORD;

    @Value("${blockchain.node.wallet.private.key}")
    private String WALLET_PRIVATE_KEY;

    @PostConstruct
    private void postConstruct() {
        web3j = Web3j.build(getWeb3jService(NODE_URL, NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD));

        credentials = Credentials.create(WALLET_PRIVATE_KEY);
        // for getting price we don't need gas
        staticGasProvider = new StaticGasProvider(BigInteger.valueOf(0), BigInteger.valueOf(0));

        dexAbiProvider = new DexAbiProvider(web3j, credentials, staticGasProvider);
    }

    public boolean isAlive(){
        EthSyncing ethSyncing;
        try {
            ethSyncing = this.web3j.ethSyncing().send();
        }catch (Exception e) {
            return false;
        }

        
        EthSyncing.Result syncResult = ethSyncing.getResult();
        if (syncResult.isSyncing()) {
            EthSyncing.Syncing syncing = (EthSyncing.Syncing) syncResult;
            long highsetBlock = Numeric.decodeQuantity(syncing.getHighestBlock()).longValue();
            long currentBlock = Numeric.decodeQuantity(syncing.getCurrentBlock()).longValue();

            long toSync = highsetBlock - currentBlock;
            return toSync <= MAX_UNSYNCED_BLOCKS;
        }else {
            return true;
        }
    }

    public DexPriceResponse getPrice(String tokenId, String currencyTokenId, double amount, int offerSide, String dexTokenId) {
        DexPriceResponse dexPriceResponse = new DexPriceResponse();
        dexPriceResponse.setAmount(amount);
        dexPriceResponse.setRequestTime(System.currentTimeMillis());

        if (offerSide == 0 || offerSide == -1) {
            dexPriceResponse.setBidPrice(bestBidPrice(tokenId, currencyTokenId, amount, dexTokenId).getBestPrice());
        }

        if (offerSide == 0 || offerSide == 1) {
            dexPriceResponse.setAskPrice(bestAskPrice(tokenId, currencyTokenId, amount, dexTokenId).getBestPrice());
        }
        dexPriceResponse.setTime(System.currentTimeMillis());
        return dexPriceResponse;
    }

    private BestPriceResponse bestAskPrice(String tokenId, String currencyTokenId, double amount, String dexTokenId) {
        int decimalsFrom = getDecimals(currencyTokenId);
        int decimalsTo = getDecimals(tokenId);

        List<List<String>> askPaths = buildPaths(currencyTokenId, tokenId);

        BigInteger weiAmountIn = BlockchainServiceUtils.toWei(amount, decimalsFrom);

        double bestAsk = Double.POSITIVE_INFINITY;
        List<String> bestPath = null;

        Map<List<String>, CompletableFuture<List>> futuresMap = new HashMap<>();
        for (List<String> path : askPaths) {
            futuresMap.put(path, dexAbiProvider.get(dexTokenId).getAmountsOut(weiAmountIn, path).sendAsync());
        }

        for (Map.Entry<List<String>, CompletableFuture<List>> resultFutureEntry : futuresMap.entrySet()) {
            CompletableFuture<List> resultFuture = resultFutureEntry.getValue();
            List<BigInteger> resultList;
            try {
                resultList = resultFuture.get();
            } catch (Exception e) {
                // no price. Skip
                continue;
            }

            BigInteger resultWei = resultList.get(resultList.size() - 1);
            double resultDouble = BlockchainServiceUtils.fromWei(resultWei, decimalsTo);
            double price = 1 / resultDouble * amount;
            if (price < bestAsk) {
                bestAsk = price;
                bestPath = resultFutureEntry.getKey();
            }
        }

        if (bestPath == null) {
            // can't get price for any path
            throw new BlockchainDataRetrievalException(String.format("Can not get ask price from %s to %s", tokenId, currencyTokenId));
        }

        return new BestPriceResponse(bestPath, bestAsk);
    }

    private BestPriceResponse bestBidPrice(String tokenId, String currencyTokenId, double amount, String dexTokenId) {
        int decimalsFrom = getDecimals(currencyTokenId);
        int decimalsTo = getDecimals(tokenId);

        List<List<String>> bidPaths = buildPaths(tokenId, currencyTokenId);

        BigInteger weiAmountOut = BlockchainServiceUtils.toWei(amount, decimalsFrom);

        double bestBid = Double.NEGATIVE_INFINITY;
        List<String> bestPath = null;

        Map<List<String>, CompletableFuture<List>> futuresMap = new HashMap<>();
        for (List<String> path : bidPaths) {
            futuresMap.put(path, dexAbiProvider.get(dexTokenId).getAmountsIn(weiAmountOut, path).sendAsync());
        }

        for (Map.Entry<List<String>, CompletableFuture<List>> resultFutureEntry : futuresMap.entrySet()) {
            CompletableFuture<List> resultFuture = resultFutureEntry.getValue();
            List<BigInteger> resultList;
            try {
                resultList = resultFuture.get();
            } catch (Exception e) {
                // no price. Skip
                continue;
            }

            BigInteger resultWei = resultList.get(0);
            double resultDouble = BlockchainServiceUtils.fromWei(resultWei, decimalsTo);
            double price = 1 / (resultDouble / amount);
            if (price > bestBid) {
                bestBid = price;
                bestPath = resultFutureEntry.getKey();
            }
        }

        if (bestPath == null) {
            // can't get price for any path
            throw new BlockchainDataRetrievalException(String.format("Can not get bid price from %s to %s. For dex:%s", tokenId, currencyTokenId, dexTokenId));
        }

        return new BestPriceResponse(bestPath, bestBid);
    }


    private List<List<String>> buildPaths(String tokenFrom, String tokenTo) {
        List<List<String>> paths = BlockchainServiceUtils.generatePaths(ConfigurationConstants.PRICE_ROUTE_COINS, MAX_LEN_ROUTE);

        List<List<String>> result = new ArrayList<>();
        // add direct path
        result.add(Arrays.asList(tokenFrom, tokenTo));

        for (List<String> p : paths) {
            // get paths without target coins and add from and to addresses
            if (!p.contains(tokenFrom) && !p.contains(tokenTo)) {
                p.add(0, tokenFrom);
                p.add(tokenTo);
                result.add(p);
            }
        }

        return result;
    }

    private Web3jService getWeb3jService(String nodeUrl, String nodeLogin, String nodePass) {
        Web3jService service;

        if (nodeUrl.startsWith("http")) {
            OkHttpClient.Builder clientBuilder = new OkHttpClient.Builder();
            if (StringUtils.hasLength(nodeLogin)) {
                clientBuilder.authenticator((route, response) -> {
                    String credential = okhttp3.Credentials.basic(NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD);
                    return response.request().newBuilder().header("Authorization", credential).build();
                });
            }
            service = new HttpService(nodeUrl, clientBuilder.build(), false);

        } else if (nodeUrl.startsWith("ws")) {
            Map<String, String> headers = new HashMap<>();
            String authString = "Basic " + Base64Utils.encodeToString(String.format("%s:%s", nodeLogin, nodePass).getBytes());
            headers.put("Authorization", authString);

            URI uri;
            try {
                uri = new URI(nodeUrl);
            } catch (URISyntaxException e) {
                throw new IllegalArgumentException(String.format("Invalid ws address: %s", nodeUrl), e);
            }

            BlockchainWebSocketClient webSocketClient = new BlockchainWebSocketClient(uri, headers, WEBSOCKET_RECONNECT_TIMEOUT_SECONDS);
            WebSocketService webSocketService = new WebSocketService(webSocketClient, false);

            try {
                webSocketService.connect();
            }catch (ConnectException e) {
                throw new IllegalStateException(String.format("Can't connect to ws: %s", nodeUrl), e);
            }

            service = webSocketService;
        } else {
            throw new IllegalArgumentException(String.format("Invalid node address: %s", nodeUrl));
        }

        return service;
    }

    private int getDecimals(String tokenId) {
        if (!decimalsMap.containsKey(tokenId)) {
            int decimals;
            try {
                decimals = getCoinAbi(tokenId).decimals().send().intValue();
            } catch (Exception e) {
                throw new BlockchainDataRetrievalException(String.format("Can't get decimals for tokenId: %s", tokenId), e);
            }
            decimalsMap.put(tokenId, decimals);
        }
        return decimalsMap.get(tokenId);
    }

    private CoinAbi getCoinAbi(String tokenId) {
        return CoinAbi.load(tokenId, web3j, credentials, staticGasProvider);
    }
}


