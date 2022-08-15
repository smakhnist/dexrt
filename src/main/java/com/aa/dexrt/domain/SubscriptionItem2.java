package com.aa.dexrt.domain;

import com.aa.dexrt.api.request.StrategyType;
import lombok.Data;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Map;

@Data
public class SubscriptionItem2 {
    private WebSocketSession session;

    private String clientRequestId;
    private StrategyType strategyType;

    private Map<InstrumentKey, List<Double>> amounts;
}
