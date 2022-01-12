package com.aa.dexrt.controller;

import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;
import com.aa.dexrt.util.ThreadUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dexrt/stub")
@Profile("local-stub")
public class StubController {
    @Value("${stub.price.service.sleepPeriodMillis}")
    private int sleepPeriodMillis;

    @GetMapping("/price")
    public DexPriceResponse getPrice(@RequestParam("token_id") String tokenId,
                                     @RequestParam("currency_token_id") String quoteCurrencyTokenId,
                                     @RequestParam("amount") double amount,
                                     @RequestParam(value = "offer_side", required = false, defaultValue = "0") int offerSide,
                                     @RequestParam(value = "dex_token_id", required = false) String dexTokenId) {
        long requestTime = System.currentTimeMillis();
        ThreadUtil.safeSleep(sleepPeriodMillis);
        double price = System.currentTimeMillis() / 10000000000.0;
        return DexPriceResponse.builder()
                .askPrice(offerSide >= 0 ? price : null)
                .bidPrice(offerSide <= 0 ? price : null)
                .requestTime(requestTime)
                .time(System.currentTimeMillis())
                .amount(amount)
                .build();
    }
}
