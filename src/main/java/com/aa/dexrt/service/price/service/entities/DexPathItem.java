package com.aa.dexrt.service.price.service.entities;

import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.InstrumentKey;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class DexPathItem {
    InstrumentKey instrumentKey;
    String tokenFrom;
    String tokenTo;
    List<String> tokensPath;
    DexInfo dex;

    @JsonIgnore
    public DexPathItem cloneWithTokensPath(List<String> tokensPath) {
        return new DexPathItem(instrumentKey, tokenFrom, tokenTo, tokensPath, dex);
    }
}