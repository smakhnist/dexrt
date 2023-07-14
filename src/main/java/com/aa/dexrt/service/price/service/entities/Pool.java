package com.aa.dexrt.service.price.service.entities;

import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.BlockchainPriceServiceUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.web3j.crypto.Keys;

import java.math.BigInteger;
import java.util.List;
import java.util.Objects;

@Data
@NoArgsConstructor
@EqualsAndHashCode
public class Pool {
    private String dexName;
    private String token0;
    private String token1;
    private String poolTokenId;
    int fee;
    private boolean exists;
    @EqualsAndHashCode.Exclude
    private long hash1;
    @EqualsAndHashCode.Exclude
    private long hash2;
    @EqualsAndHashCode.Exclude
    private long lastCheckingTime;
    @EqualsAndHashCode.Exclude
    private double currencyBalanceInUsd;

    public Pool(String dexName, String token0, String token1, String poolTokenId, int fee, boolean exists, double currencyBalanceInUsd) {
        this.dexName = dexName;
        this.fee = fee;
        this.currencyBalanceInUsd = currencyBalanceInUsd;
        this.poolTokenId = poolTokenId;
        List<String> tokens = BlockchainPriceServiceUtils.sortTokens(Keys.toChecksumAddress(token0), Keys.toChecksumAddress(token1));
        this.token0 = tokens.get(0);
        this.token1 = tokens.get(1);
        this.exists = exists;
        this.hash1 = Objects.hash(dexName, token0.toLowerCase(), token1.toLowerCase(), fee);
        this.hash2 = Objects.hash(dexName, token1.toLowerCase(), token0.toLowerCase(), fee);
        this.lastCheckingTime = System.currentTimeMillis();
    }

    public static long buildPoolHashCode(String dexName, String token0, String token1, int fee) {
        return Objects.hash(dexName, token0.toLowerCase(), token1.toLowerCase(), fee);
    }

    public int daysAfterLastChecking() {
        return (int) Math.ceil((System.currentTimeMillis() - lastCheckingTime) / 1000D / 60 / 60 / 24);
    }
}
