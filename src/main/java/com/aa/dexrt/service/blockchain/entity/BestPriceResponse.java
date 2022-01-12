package com.aa.dexrt.service.blockchain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class BestPriceResponse {
    List<String> bestPath;
    double bestPrice;
}
