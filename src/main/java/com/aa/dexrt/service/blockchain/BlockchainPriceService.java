package com.aa.dexrt.service.blockchain;

import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.exception.NoDexPriceException;
import com.aa.dexrt.service.blockchain.abi.CoinAbi;
import com.aa.dexrt.service.blockchain.entity.BestPriceResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.apache.commons.codec.binary.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.Base64Utils;
import org.springframework.util.ObjectUtils;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.Web3jService;
import org.web3j.protocol.http.HttpService;
import org.web3j.protocol.websocket.WebSocketClient;
import org.web3j.protocol.websocket.WebSocketService;
import org.web3j.tx.gas.StaticGasProvider;

import javax.annotation.PostConstruct;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class BlockchainPriceService {

    private DexAbiProvider dexAbiProvider;
    private Credentials credentials;
    private StaticGasProvider staticGasProvider;
    private Web3j web3j;
    private final Map<String, Integer> decimalsMap = new HashMap<>();

    private final List<String> PRICE_ROUTE_COINS = Arrays.asList(
            "0xbb4cdb9cbd36b01bd1cbaebf2de08d9173bc095c", // WBNB
            "0xe9e7cea3dedca5984780bafc599bd69add087d56", // BUSD
            "0x2170ed0880ac9a755fd29b2688956bd959f933f8", // ETH
            "0x55d398326f99059fF775485246999027B3197955", // USDT
            "0x7130d2a12b9bcbfae4f2634d864a1ee1ce3ead9c", // BTCB
            "0x8AC76a51cc950d9822D68b83fE1Ad97B32Cd580d" // USDC
    );

    private final int MAX_LEN_ROUTE = 1;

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

    public DexPriceResponse getPrice(String tokenId, String currencyTokenId, double amount, int offerSide, String dexTokenId) {
        Double askPrice = null;
        Double bidPrice = null;
        String error = "0";
        String reason = null;
        try {
            if (offerSide == 0 || offerSide == -1) {
                bidPrice = bestBidPrice(tokenId, currencyTokenId, amount, dexTokenId).getBestPrice();
            }

            if (offerSide == 0 || offerSide == 1) {
                askPrice = bestAskPrice(tokenId, currencyTokenId, amount, dexTokenId).getBestPrice();
            }
        }catch (Exception e) {
            error = "1";
            reason = e.toString();
        }


        DexPriceResponse dexPriceResponse = DexPriceResponse.builder()
                .bidPrice(bidPrice)
                .askPrice(askPrice)
                .reason(reason)
                .error(error)
                .requestTime(System.currentTimeMillis())
                .build();

        return dexPriceResponse;
    }

    private BestPriceResponse bestAskPrice(String tokenId, String currencyTokenId, double amount, String dexTokenId) throws Exception{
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
            }catch (Exception e) {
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
            throw new NoDexPriceException(String.format("Can not get ask price for path from %s to %s", tokenId, currencyTokenId));
        }

        return new BestPriceResponse(bestPath, bestAsk);
    }

    private BestPriceResponse bestBidPrice(String tokenId, String currencyTokenId, double amount, String dexTokenId) throws Exception{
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
            }catch (Exception e) {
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
            throw new NoDexPriceException(String.format("Can not get bid price for path from %s to %s", tokenId, currencyTokenId));
        }

        return new BestPriceResponse(bestPath, bestBid);
    }


    private List<List<String>> buildPaths(String tokenFrom, String tokenTo) {
        List<List<String>> paths = BlockchainServiceUtils.generatePaths(PRICE_ROUTE_COINS, MAX_LEN_ROUTE);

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
            if (!ObjectUtils.isEmpty(nodeLogin)) {
                clientBuilder.authenticator((route, response) -> {
                    String credential = okhttp3.Credentials.basic(NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD);
                    return response.request().newBuilder().header("Authorization", credential).build();
                });
            }
            service = new HttpService(nodeUrl, clientBuilder.build(), false);

        } else if (nodeUrl.startsWith("ws")) {
            Map<String, String> headers = new HashMap<>();
            String authString = "Basic " +
                    Base64Utils.encodeToString(
                            String.format("%s:%s", nodeLogin,nodePass)
                                    .getBytes()
                    );
            headers.put("Authorization", authString);

            URI uri = null;
            try {
                uri = new URI(nodeUrl);
            } catch (URISyntaxException e) {
                throw new IllegalArgumentException(String.format("Invalid ws address: %s", nodeUrl));
            }

            WebSocketClient webSocketClient = new WebSocketClient(uri, headers);
            WebSocketService webSocketService = new WebSocketService(webSocketClient, false);

            try {
                webSocketService.connect();
            }catch (ConnectException e) {
                throw new RuntimeException(String.format("Can't connect to ws: %s", nodeUrl));
            }

            service = webSocketService;

        }else {
            throw new IllegalArgumentException(String.format("Invalid node address: %s", nodeUrl));
        }

        return service;
    }


    private int getDecimals(String tokenId) throws Exception {
        if (!decimalsMap.containsKey(tokenId)) {
            decimalsMap.put(tokenId, getCoinAbi(tokenId).decimals().send().intValue());
        }
        return decimalsMap.get(tokenId);
    }

    private CoinAbi getCoinAbi(String tokenId) {
        return CoinAbi.load(tokenId, web3j, credentials, staticGasProvider);
    }
}


