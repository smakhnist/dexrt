package com.aa.dexrt.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.aa.dexrt.component.RestCaller;
import com.aa.dexrt.service.exception.BlockchainNodesNotResponding;
import com.aa.dexrt.util.NetUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class DexPriceCallerService {

    @Value("${dex.service.endpoint.primary}")
    private String PRIMARY_SERVICE_ENDPOINT;

    @Value("${dex.service.endpoint.secondary}")
    private String SECONDARY_SERVICE_ENDPOINT;

    public String getActiveNodeEndpoint(RestCaller restCaller) {
        List<String> nodesApiPool = List.of(PRIMARY_SERVICE_ENDPOINT, Optional.ofNullable(SECONDARY_SERVICE_ENDPOINT).orElse(""));
        for (String endpoint : nodesApiPool) {
            if (!endpoint.isEmpty()) {
                try {
                    String response = restCaller.callForObject(NetUtil.buildUrl(endpoint, "health-check"), HttpMethod.GET, Map.of(), String.class);
                    if (Boolean.parseBoolean(response)) {
                        return endpoint;
                    }
                } catch (Exception e) {
                    log.error("Error on health-check for {}", endpoint, e);
                }
            }
        }
        throw new BlockchainNodesNotResponding(nodesApiPool);
    }
}
