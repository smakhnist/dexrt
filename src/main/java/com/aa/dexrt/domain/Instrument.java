package com.aa.dexrt.domain;

import java.util.Set;

import lombok.Data;
import org.springframework.data.annotation.Id;

@Data
public class Instrument {
    private static final Set<String> SUPPORTED_QUOTE_CURRENCIES = Set.of("BNB", "BUSD", "USDT", "BTC", "ETH");

    @Id
    private String id;
    private String pair;
    private String tokenId;

    public String getQuoteCurrency() {
        for (String currency : SUPPORTED_QUOTE_CURRENCIES) {
            if (pair.endsWith(currency)) {
                return currency;
            }
        }
        throw new IllegalStateException(String.format("Unsupported quote currency for pair %s", pair));
    }
}
