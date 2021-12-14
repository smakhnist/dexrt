package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Builder
public class DexOfferRT {


    @JsonProperty(value = "isAsk")
    private boolean isAsk;

    @JsonProperty(value = "pair")
    private String pair;

    @JsonProperty(value = "price")
    private double price;

    @JsonProperty(value = "amount")
    private double amount;

    @JsonProperty(value = "time")
    private long time;
}
