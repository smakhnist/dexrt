package com.aa.dexrt.service.publisher;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.SubscriptionItemKey;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.publisher.predicates.DexArbPredicate;
import com.aa.dexrt.util.Triple;
import com.aa.dexrt.util.Tuple;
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
    public List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> handle(List<SubscriptionItem> subscriptionItems, Instrument instrument,
                                                                               Map<SubscriptionItemKey, PriceResponse> currentResponseCache) {
        List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> feedUpdates = new ArrayList<>();
        for (SubscriptionItem subscriptionItem : subscriptionItems) {
            try {
                PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, subscriptionItem.getAmount());
                if (priceResponse != null) {
                    currentResponseCache.put(subscriptionItem.getKey(), priceResponse);
                    if (!dexArbPredicate.testPopulate(priceResponse)) {
                        break;
                    }
                    feedUpdates.add(new Triple<>(subscriptionItem, priceResponse, null));
                }
            } catch (Exception e) {
                log.error("Can not get price", e);
            }
        }
        return feedUpdates;
    }
}
