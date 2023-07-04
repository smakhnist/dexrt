package com.aa.dexrt.service.price.service.entities;

import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jnr.ffi.annotations.In;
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
    DexPair dexPair;
    String tokenFrom;
    String tokenTo;
    List<String> tokensPath;
    List<Integer> fees;

    @JsonIgnore
    public DexPathItem cloneWithTokensPath(List<String> tokensPath) {
        return new DexPathItem(dexPair, tokenFrom, tokenTo, tokensPath, fees);
    }
}