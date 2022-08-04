package com.aa.dexrt.service.publisher;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.Tuple;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class CurrentMapCompleteUpdateHandler implements SubscriptionItemsHandler{
    @Override
    public void handle(List<SubscriptionItem> subscriptionItems, Instrument instrument, Map<SubscriptionItem, PriceResponse> currentResponseCache, Consumer<Tuple<SubscriptionItem, PriceResponse>> onNewFeedUpdateAction) {
        //todo
    }
}
