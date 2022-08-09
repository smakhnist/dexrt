package com.aa.dexrt.service;

import java.util.Map;
import java.util.Set;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@AllArgsConstructor
@Builder
@Getter
public class RTFeedPublisherStats {
    private final int activeSessions;
    private final int subscriptionItems;
    private final Map<String, Set<String>> allUpdatesMapping;
}
