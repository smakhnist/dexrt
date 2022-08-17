package com.aa.dexrt.domain;

import com.aa.dexrt.api.request.StrategyType;

import java.util.List;
import java.util.Map;

public class ClientRequestInfo {
    private String sessionId;
    private String clientRequestId;
    private StrategyType strategyType;

    private Map<InstrumentKey, List<Double>> amounts;
}
