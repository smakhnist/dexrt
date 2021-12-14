package com.aa.dexrt.api;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class ClientRequestVO {
    @JsonProperty(value = "operation", required = true)
    private String operation; // "subscribe_ask" / "subscribe_bid" / "ping"
    @JsonProperty(value = "dex", required = true)
    private String dex; // "pancakeswap"
    @JsonProperty(value = "amount", required = true)
    private Map<String, Double> amount; // {"BNB" : 0.2, "BUSD" : 100}
    @JsonProperty(value = "symbols", required = true)
    private List<String> symbols;
    @JsonProperty(value = "requestId", required = false)
    private Long clientRequestId; // todo later
}
