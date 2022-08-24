package com.aa.dexrt.domain;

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

    private boolean corePair;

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
        return InstrumentUtil.getQuoteCurrency(pair);
    }

    @JsonIgnore
    public String getBaseCurrency() {
        return InstrumentUtil.getBaseCurrency(pair, getQuoteCurrency());
    }
}
