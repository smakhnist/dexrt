package com.aa.dexrt.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@AllArgsConstructor
@Builder
public class LevelItemKey {
    private InstrumentKey instrumentKey;
    private double amount;
}
