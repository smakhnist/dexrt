package com.aa.dexrt.service.price.service.entities;

import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigInteger;
import java.util.List;

@Data
@Builder
public class QuoterPriceMulticallRequest {
    boolean funcInput;
    BigInteger amountWei;
    double amountUsd;
    double amount;
    List<Integer> fees;
    List<String> path;
    DexPair dexPair;
    int decimalsTo;
    String tokenId;
    String currencyTokenId;

}
