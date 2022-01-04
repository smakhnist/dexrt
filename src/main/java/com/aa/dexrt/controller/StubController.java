package com.aa.dexrt.controller;

import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.util.ThreadUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dexrt/stub")
@Profile("local-stub")
public class StubController {
    @Value("${dex.service.stub.sleepPeriodMillis}")
    private int sleepPeriodMillis;

    @GetMapping("/health-check")
    public String healthCheck() {
        return "true";
    }

    @PostMapping("/bid_price")
    public DexPriceResponse getBidPrice(@RequestParam("token_id") String tokenId, @RequestParam("currency_token_id") String quoteCurrencyTokenId,
                                        @RequestParam("amount") double amount, @RequestParam(value = "dex_token_id", required = false) String dexTokenId) {
        return buildStub(false, tokenId, quoteCurrencyTokenId, amount, dexTokenId);
    }

    @PostMapping("/ask_price")
    public DexPriceResponse getAskPrice(@RequestParam("token_id") String tokenId, @RequestParam("currency_token_id") String quoteCurrencyTokenId,
                                        @RequestParam("amount") double amount, @RequestParam(value = "dex_token_id", required = false) String dexTokenId) {
        return buildStub(true, tokenId, quoteCurrencyTokenId, amount, dexTokenId);
    }

    private DexPriceResponse buildStub(boolean isAsk, String tokenId, String currency, double amount, String dexTokenId) {
        ThreadUtil.safeSleep(sleepPeriodMillis);
        double price = System.currentTimeMillis() / 1000000000000.0;
        return DexPriceResponse.builder()
                .askPrice(price)
                .bidPrice(price)
                .error("0")
                .requestTime(System.currentTimeMillis())
                .apiResponseTime(System.currentTimeMillis())
                .build();
    }
}
