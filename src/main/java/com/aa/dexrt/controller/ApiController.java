package com.aa.dexrt.controller;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.service.blockchain.BlockchainPriceService;
import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dexrt/api")
@RequiredArgsConstructor
public class ApiController {
    private final BlockchainPriceService blockchainPriceService;

    @GetMapping("health-check")
    public boolean getHealthCheck() {
        return blockchainPriceService.isAlive();
    }

    @GetMapping("/quote")
    public DexOfferRT getQuote(@RequestParam("token_id") String tokenId, @RequestParam("currency_token_id") String currencyTokenId,
                               @RequestParam("amount") double amount, @RequestParam(name = "offer_side", required = false, defaultValue = "0") int offerSide,
                               @RequestParam("dex_token_id") String dexTokenId) {
        DexPriceResponse dexPriceResponse = blockchainPriceService.getPrice(tokenId, currencyTokenId, amount, offerSide, dexTokenId);
        return DexOfferRT.builder().amount(amount)
                .ask(dexPriceResponse.getAskPrice())
                .bid(dexPriceResponse.getBidPrice())
                .time(dexPriceResponse.getResponseTime())
                .build();
    }
}
