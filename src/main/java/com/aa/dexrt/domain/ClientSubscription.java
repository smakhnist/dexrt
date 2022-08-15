package com.aa.dexrt.domain;

import com.aa.dexrt.api.request.StrategyType;
import lombok.Builder;
import lombok.Data;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadPoolExecutor;

@Data
@Builder
public class ClientSubscription {
    private WebSocketSession session;
    private ThreadPoolExecutor executor;

    private String clientRequestId;
    private StrategyType strategyType;

    private Map<InstrumentKey, Set<Double>> amounts;
}
