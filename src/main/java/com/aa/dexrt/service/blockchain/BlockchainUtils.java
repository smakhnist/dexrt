package com.aa.dexrt.service.blockchain;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;

import com.aa.dexrt.util.Triple;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.util.Base64Utils;
import org.springframework.util.StringUtils;
import org.web3j.protocol.Web3jService;
import org.web3j.protocol.http.HttpService;
import org.web3j.protocol.ipc.UnixIpcService;
import org.web3j.protocol.websocket.WebSocketService;

@Slf4j
public class BlockchainUtils {

    private final static int WEBSOCKET_RECONNECT_TIMEOUT_SECONDS = 5;

    public static final BigInteger LARGE_BIG_INTEGER =  new BigInteger("0xffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff".getBytes());

    public static final BigInteger NEGATE_LARGE_BIG_INTEGER = LARGE_BIG_INTEGER.negate();

    private static final BigInteger DOUBLE_CONVERSION_PRECISION_THRESHOLD = new BigInteger("999999999999"); // 12 of 9

    private static final Map<Integer, Triple<BigInteger, BigDecimal, Double>> POW_CONST_MAP = new HashMap<>();
    static {
        for (int i = 0; i < 32; i++) {
            POW_CONST_MAP.put(i, new Triple<>(BigInteger.TEN.pow(i), BigDecimal.TEN.pow(i), Math.pow(0.1, i)));
        }
    }

    public static BigInteger toWei(double amount, int decimals) {
        BigDecimal number = new BigDecimal(amount, MathContext.DECIMAL64);
        return number.multiply(POW_CONST_MAP.get(decimals).getV2()).toBigInteger();
    }

    public static double fromWei(BigInteger wei, int decimals) {
        if (wei.compareTo(DOUBLE_CONVERSION_PRECISION_THRESHOLD) > 0) {
            Triple<BigInteger, BigDecimal, Double> powConst = POW_CONST_MAP.get(decimals);
            BigInteger[] divAndReminder = wei.divideAndRemainder(powConst.getV1());
            return divAndReminder[0].doubleValue() + divAndReminder[1].doubleValue() * powConst.getV3();
        } else {
            return fromWeiDoubleConvert(wei, decimals);
        }
    }

    @Deprecated
    public static double fromWeiObsolete(BigInteger wei, int decimals) {
        return new BigDecimal(wei).divide(BigDecimal.TEN.pow(decimals)).doubleValue();
    }

    public static double fromWeiDoubleConvert(BigInteger wei, int decimals) {
        double x = wei.doubleValue();
        for (int i = 0; i < decimals; ++i) {
            x = x / 10;
        }
        return x;
    }

    public static Web3jService getWeb3jService(String nodeUrl, String nodeLogin, String nodePass) {
        Web3jService service;
        if (nodeUrl.startsWith("http")) {
            OkHttpClient.Builder clientBuilder = new OkHttpClient.Builder();
            if (StringUtils.hasLength(nodeLogin)) {
                clientBuilder.authenticator((route, response) -> {
                    String credential = okhttp3.Credentials.basic(nodeLogin, nodePass);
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
        } else if (nodeUrl.endsWith(".ipc")) {
            return new UnixIpcService(nodeUrl, false);
        } else {
            throw new IllegalArgumentException(String.format("Invalid node address: %s", nodeUrl));
        }

        return service;
    }
}
