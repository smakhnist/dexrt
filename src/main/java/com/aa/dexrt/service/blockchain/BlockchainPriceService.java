package com.aa.dexrt.service.blockchain;

import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;

public interface BlockchainPriceService {
    boolean isAlive();

    DexPriceResponse getPrice(String tokenId, String currencyTokenId, double amount, int offerSide, String dexTokenId);
}
