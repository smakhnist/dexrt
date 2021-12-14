package com.aa.dexrt.service;

import java.util.Date;
import java.util.Map;
import javax.annotation.PostConstruct;

import com.aa.dexrt.component.RestCallerService;
import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.repository.InstrumentRepository;
import com.aa.dexrt.util.NetUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DexPriceCallerService {
    private final RestCallerService restCallerService;

    @Value("dex.service.endpoint")
    private String serviceEndpoint;

    private String bidServiceEndpoint;
    private String askServiceEndpoint;

    @PostConstruct
    private void init() {
        this.bidServiceEndpoint = NetUtil.buildUrl(serviceEndpoint, "bid_price");
        this.askServiceEndpoint = NetUtil.buildUrl(serviceEndpoint, "ask_price");
    }

    public DexPriceResponse call(String tokenId, String currency, double amount, boolean isAsk) {
        long requestTime = System.currentTimeMillis();
        final Map<String, Object> params = Map.of("token_id", tokenId, "currency", currency, "amount", String.valueOf(amount));
        String url = isAsk ? askServiceEndpoint : bidServiceEndpoint;
        DexPriceResponse response = restCallerService.callForObject(url, HttpMethod.POST, new HttpHeaders(), params, DexPriceResponse.class);
        response.setRequestTime(requestTime);
        response.setApiResponseTime(System.currentTimeMillis());
        return response;
    }
}
