package com.aa.dexrt.service.publisher;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.SubscriptionItemKey;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.Triple;
import com.aa.dexrt.util.Tuple;

public interface SubscriptionItemsHandler {
    List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> handle(List<SubscriptionItem> subscriptionItems, Instrument instrument, Map<SubscriptionItemKey, PriceResponse> currentResponseCache);
}
