package com.aa.dexrt.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@AllArgsConstructor
@Builder
@Getter
public class RTFeedPublisherStats {
    private final int activeSessions;
    private final int subscriptionItems;
    private final int currentPoolSize;
}
