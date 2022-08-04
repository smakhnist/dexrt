package com.aa.dexrt.service.publisher;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.IAction;
import com.aa.dexrt.util.Tuple;
import kotlin.coroutines.jvm.internal.SuspendFunction;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Slf4j
public class DexArbSubscriptionItemsHandler implements SubscriptionItemsHandler {

    private final BlockchainPriceService blockchainPriceService;

    public DexArbSubscriptionItemsHandler(BlockchainPriceService blockchainPriceService) {
        this.blockchainPriceService = blockchainPriceService;
    }

    @Override
    public void handle(List<SubscriptionItem> subscriptionItems, Instrument instrument, Map<SubscriptionItem, PriceResponse> currentResponseCache, Consumer<Tuple<SubscriptionItem, PriceResponse>> onNewFeedUpdateAction) {
        List<Tuple<SubscriptionItem, PriceResponse>> feedUpdates = new ArrayList<>();
        for (SubscriptionItem subscriptionItem : subscriptionItems) {
            try {
                PriceResponse priceResponse = blockchainPriceService.getPrice(instrument, subscriptionItem.getAmount());
                if (priceResponse != null) {
                    if (priceResponse.getAskPrice() > priceResponse.getBidPrice()){ // if normal condition and no negative spread - we stop there
                        break;
                    }
                    feedUpdates.add(new Tuple<>(subscriptionItem, priceResponse));
                    currentResponseCache.put(subscriptionItem, priceResponse);
                }
            } catch (Exception e) {
                log.error("Can not get price", e);
            }
        }

        for (int i = feedUpdates.size() - 1; i >= 0; i--) { // sending in desc order (larger amount first)
            Tuple<SubscriptionItem, PriceResponse> feedUpdate = feedUpdates.get(i);
            onNewFeedUpdateAction.accept(feedUpdate);
        }
    }
}
