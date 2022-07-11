package com.aa.dexrt.domain;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;

@Data
public class Instrument {
    @Id
    private String id;

    private String pair;

    private String primaryDexTokenId;

    private double binanceExchangeStepSize;
    private double binancePriceTickSize;

    // for binance_exit
    private String binanceBaseCoinTokenId;
    private String binanceQuoteCoinTokenId; // quote currency {BTC, ETH, USDT, BUSD, BNB} token Id

    private DexInfo primaryDexInfo;

    @JsonIgnore
    @Transient
    private String quoteCurrency;

    @JsonIgnore
    @Transient
    private String quoteCurrencyTokenId;

    @JsonIgnore
    @Transient
    private InstrumentKey key;

    public static String getQuoteCurrency(String pair){
        for (String quoteCurrency : ConfigurationConstants.SUPPORTED_QUOTE_CURRENCIES) {
            if (pair.endsWith(quoteCurrency)) {
                return quoteCurrency;
            }
        }
        throw new IllegalArgumentException(String.format("Unsupported quote currency for pair %s", pair));
    }
}
