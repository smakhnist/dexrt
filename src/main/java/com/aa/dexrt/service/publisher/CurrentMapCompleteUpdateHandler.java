package com.aa.dexrt.service.publisher;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.LevelItemKey;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.Triple;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class CurrentMapCompleteUpdateHandler implements SubscriptionItemsHandler {
    private final BlockchainPriceService blockchainPriceService;

    public CurrentMapCompleteUpdateHandler(BlockchainPriceService blockchainPriceService) {

        this.blockchainPriceService = blockchainPriceService;
    }

    @Override
    public void handle(List<SubscriptionItem> subscriptionItems, Instrument instrument, Map<LevelItemKey, PriceResponse> currentResponseCache) {
        for (SubscriptionItem subscriptionItem : subscriptionItems) {
            try {
                PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, subscriptionItem.getAmount());
                if (priceResponse != null) {
                    currentResponseCache.put(subscriptionItem.getKey(), priceResponse);
                }
            } catch (Exception e) {
                log.error("Can not get price", e);
            }
        }
    }
}
