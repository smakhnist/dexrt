package com.aa.dexrt.service.blockchain;

import lombok.extern.slf4j.Slf4j;
import org.springframework.util.Base64Utils;
import org.web3j.protocol.Web3jService;
import org.web3j.protocol.websocket.WebSocketService;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;

@Slf4j
public class BlockchainUtils {

    private final static int WEBSOCKET_RECONNECT_TIMEOUT_SECONDS = 5;

    public static final BigInteger LARGE_BIG_INTEGER =  new BigInteger("0xffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff".getBytes());

    public static final BigInteger NEGATE_LARGE_BIG_INTEGER = LARGE_BIG_INTEGER.negate();

    public static final BigInteger DOUBLE_CONVERSION_PRECISION_THRESHOLD = new BigInteger("9999999999999999999999999"); // 25 of 9



    public static BigInteger toWei(double amount, int decimals) {
        BigDecimal number = new BigDecimal(amount);
        return number.multiply(BigDecimal.TEN.pow(decimals)).toBigInteger();
    }

    public static double fromWei(BigInteger wei, int decimals) {
        if (wei.compareTo(DOUBLE_CONVERSION_PRECISION_THRESHOLD) > 0) {
            log.warn("Wei length more than 25. Use slow fromWei calculation method");
            return new BigDecimal(wei).divide(BigDecimal.TEN.pow(decimals)).doubleValue();
        }else {
            return fromWeiFast(wei, decimals);
        }
    }

    public static double fromWeiFast(BigInteger wei, int decimals) {
        double x = wei.doubleValue();
        for (int i = 0; i < decimals; ++i) {
            x = x / 10;
        }
        return x;
    }

    public static Web3jService getWeb3jService(String nodeUrl, String nodeLogin, String nodePass) {
        Web3jService service;

        if (nodeUrl.startsWith("ws")) {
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
}
