package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Builder
public class DexOfferRT implements DexrtMessage {

    @JsonProperty("messageType")
    private final String messageType = "quote";

    @JsonProperty(value = "pair")
    private final String pair;

    @JsonProperty(value = "bid")
    private final Double bid;

    @JsonProperty(value = "ask")
    private final Double ask;

    @JsonProperty(value = "amount")
    private final double amount;

    @JsonProperty(value = "time")
    private final long time;
}
