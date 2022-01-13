package com.aa.dexrt.service.blockchain;

import java.util.Map;

import com.aa.dexrt.component.RestCaller;
import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Profile("local-stub")
@Slf4j
public class StubBlockchainPriceService implements BlockchainPriceService {
    private final RestCaller restCaller;

    @Value("${stub.price.service.endpoint}")
    private String stubEndpoint;

    @Override
    public boolean isAlive() {
        return true;
    }

    @Override
    public DexPriceResponse getPrice(String tokenId, String currencyTokenId, double amount, int offerSide, String dexTokenId) {
        Map<String, Object> params = Map.of(
                "token_id", tokenId,
                "currency_token_id", currencyTokenId,
                "amount", amount,
                "offer_side", offerSide,
                "dex_token_id", dexTokenId);
        return restCaller.callForObject(stubEndpoint, HttpMethod.GET, params, DexPriceResponse.class);
    }
}
