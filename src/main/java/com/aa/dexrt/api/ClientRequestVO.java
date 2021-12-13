package com.aa.dexrt.api;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

@Getter
public class ClientRequestVO {
    @JsonProperty(value = "operation")
    private String operation;
    @JsonProperty(value = "amount")
    private Map<String, Double> amount; // {"BNB" : 0.2, "BUSD" : 100}
    @JsonProperty(value = "symbols")
    private List<String> symbols;
    @JsonProperty(value = "requestId")
    private Long clientRequestId; // todo later
}
