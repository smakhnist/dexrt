package com.aa.dexrt.service.publisher;

import java.util.List;
import java.util.Map;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.LevelItemKey;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.Triple;

public interface SubscriptionItemsHandler {
    void handle(List<SubscriptionItem> subscriptionItems, Instrument instrument, Map<LevelItemKey, PriceResponse> currentResponseCache);
}
