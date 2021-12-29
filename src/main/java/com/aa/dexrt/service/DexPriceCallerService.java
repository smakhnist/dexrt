package com.aa.dexrt.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.aa.dexrt.component.RestCaller;
import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.service.exception.BlockchainNodesNotResponding;
import com.aa.dexrt.util.NetUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class DexPriceCallerService {

    @Value("${dex.service.endpoint.primary}")
    private String PRIMARY_SERVICE_ENDPOINT;

    @Value("${dex.service.endpoint.secondary}")
    private String SECONDARY_SERVICE_ENDPOINT;

    public DexPriceResponse call(RestCaller restCaller, String activeServiceEndpoint, String tokenId, String currencyTokenId, double amount, boolean isAsk,
                                 String dexTokenId) {
        long requestTime = System.currentTimeMillis();
        final Map<String, Object> params = Map.of("token_id", tokenId, "currency_token_id", currencyTokenId, "amount", String.valueOf(amount));
        String url = isAsk ? NetUtil.buildUrl(activeServiceEndpoint, "ask_price") : NetUtil.buildUrl(activeServiceEndpoint, "bid_price");
        DexPriceResponse response = restCaller.callForObject(url, HttpMethod.POST, new HttpHeaders(), params, DexPriceResponse.class);
        response.setRequestTime(requestTime);
        response.setApiResponseTime(System.currentTimeMillis());
        return response;
    }

    public String getActiveNodeEndpoint(RestCaller restCaller) {
        List<String> nodesApiPool = List.of(PRIMARY_SERVICE_ENDPOINT, Optional.ofNullable(SECONDARY_SERVICE_ENDPOINT).orElse(""));
        for (String endpoint : nodesApiPool) {
            if (!endpoint.isEmpty()) {
                try {
                    String response = restCaller.callForObject(NetUtil.buildUrl(endpoint, "health-check"), HttpMethod.GET, Map.of(), String.class);
                    if (Boolean.parseBoolean(response)) {
                        return endpoint;
                    }
                } catch (Exception e) {
                    log.error("Error on health-check for {}", endpoint, e);
                }
            }
        }
        throw new BlockchainNodesNotResponding(nodesApiPool);
    }
}
