package com.aa.dexrt.service.price.service.entities;

import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.InstrumentKey;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class DexPathItem {
    InstrumentKey instrumentKey;
    String tokenFrom;
    String tokenTo;
    DexInfo dex;

    @JsonIgnore
    public DexPathItem reverseFromTo() {
        return new DexPathItem(instrumentKey, tokenTo, tokenFrom, dex);
    }
}