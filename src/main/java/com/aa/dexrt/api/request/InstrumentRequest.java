package com.aa.dexrt.api.request;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class InstrumentRequest {
    @JsonProperty(value = "pair", required = true)
    private String pair;

    @JsonProperty(value = "dex", required = true)
    private String dex;

    @JsonProperty(value = "amounts", required = true)
    private List<Double> amounts;
}
