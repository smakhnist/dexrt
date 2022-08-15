package com.aa.dexrt.service.publisher;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.SubscriptionItem2;
import com.aa.dexrt.domain.LevelItemKey;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.publisher.predicates.DexArbPredicate;
import com.aa.dexrt.util.Triple;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class DexArbSubscriptionItemsHandler implements SubscriptionItemsHandler {

    private final BlockchainPriceService blockchainPriceService;
    private final DexArbPredicate dexArbPredicate;

    public DexArbSubscriptionItemsHandler(BlockchainPriceService blockchainPriceService, DexArbPredicate dexArbPredicate) {
        this.blockchainPriceService = blockchainPriceService;
        this.dexArbPredicate = dexArbPredicate;
    }

    @Override
    public void handle(Set<LevelItemKey> levelItemKeys, Instrument instrument,
                                                                           Map<LevelItemKey, PriceResponse> currentResponseCache) {
        for (LevelItemKey levelItemKey : levelItemKeys) {
            try {
                PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, levelItemKey.getAmount());
                if (priceResponse != null) {
                    currentResponseCache.put(levelItemKey, priceResponse);
                    if (!dexArbPredicate.testPopulate(priceResponse)) {
                        break;
                    }
                }
            } catch (Exception e) {
                log.error("Can not get price", e);
            }
        }
    }
}
