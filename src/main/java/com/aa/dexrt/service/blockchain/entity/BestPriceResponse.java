package com.aa.dexrt.service.blockchain.entity;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Deprecated
public class BestPriceResponse {
    List<String> bestPath;
    double bestPrice;
}
