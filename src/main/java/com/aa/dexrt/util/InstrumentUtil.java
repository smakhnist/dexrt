package com.aa.dexrt.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class InstrumentUtil {
    private static final Set<String> SUPPORTED_QUOTE_CURRENCIES = Set.of("BNB", "BUSD", "USDT", "BTC", "ETH");

    public static String getQuoteCurrency(String pair) {
        for (String quoteCurrency : SUPPORTED_QUOTE_CURRENCIES) {
            if (pair.endsWith(quoteCurrency)) {
                return quoteCurrency;
            }
        }
        throw new IllegalArgumentException(String.format("Unsupported quote currency for pair %s", pair));
    }

    public static Map<String, List<String>> buildQuoteCurrencyToPairsMap(Collection<String> pairs) {
        Map<String, List<String>> map = new HashMap<>(SUPPORTED_QUOTE_CURRENCIES.size());
        for (String pair : pairs) {
            String quoteCurrency = getQuoteCurrency(pair);
            map.putIfAbsent(quoteCurrency, new ArrayList<>());
            map.get(quoteCurrency).add(pair);
        }
        return map;
    }
}
