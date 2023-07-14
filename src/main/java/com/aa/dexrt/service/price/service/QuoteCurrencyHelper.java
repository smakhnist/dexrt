package com.aa.dexrt.service.price.service;

import com.aa.dexrt.component.RestCaller;
import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.util.AsyncCachedSupplier;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Slf4j
@Component
@RequiredArgsConstructor
public class QuoteCurrencyHelper {
    private static final String BINANCE_PUBLIC_REST_ENDPOINT = "https://api.binance.com/api/v3/ticker/price";
    private static final int UPDATE_PRICES_CACHE_MS = 60000; // 1 minute
    private final RestCaller restCaller;

    private final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final Map<String, Double> cache = new HashMap<>();

    @NoArgsConstructor
    @Data
    private static class BinancePriceResponse{
        @JsonProperty("symbol")
        private String symbol;
        @JsonProperty("price")
        private double price;
    }

    @PostConstruct
    private void postConstruct() {
        updateCache();
    }


    @Scheduled(fixedDelay = UPDATE_PRICES_CACHE_MS, initialDelay = UPDATE_PRICES_CACHE_MS)
    private void updateCache() {
        List<Map<String, Object>> pricesListOfMap = restCaller.callForObject(BINANCE_PUBLIC_REST_ENDPOINT, HttpMethod.GET, new HashMap<>(), List.class);
        List<BinancePriceResponse> prices = OBJECT_MAPPER.convertValue(pricesListOfMap, new TypeReference<>() {
        });

        for (BinancePriceResponse price : prices) {
            cache.put(price.symbol.toUpperCase(), price.getPrice());
        }
    }

    public Double getQuoteCurrencyPrice(String quoteCurrency) {
        if (!isStableQuoteCurrency(quoteCurrency)) {
            String quoteCurrencyPair = formatCurrency(quoteCurrency) + "USDT";
            if (!cache.containsKey(quoteCurrencyPair)){
                log.error("Unable to retrieve quoteCurrencyPair {}", quoteCurrencyPair);
                return null;
            }
            return cache.get(quoteCurrencyPair);

        } else {
            return 1.0;
        }
    }

    private String formatCurrency(String quoteCurrency) {
        return quoteCurrency.replace("WBNB", "BNB")
                .replace("BTCB", "BTC")
                .toUpperCase();
    }

    private static boolean isStableQuoteCurrency(String quoteCurrency) {
        return ConfigurationConstants.STABLES_COINS.contains(quoteCurrency.toUpperCase());
    }
}
