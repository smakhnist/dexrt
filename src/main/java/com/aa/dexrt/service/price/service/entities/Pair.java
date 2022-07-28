package com.aa.dexrt.service.price.service.entities;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigInteger;
import java.util.Objects;

@Data
@NoArgsConstructor
@EqualsAndHashCode // todo not sure if we still need EqualsAndHashCode
public class Pair {

    String dexName;
    String token0;
    String token1;
    @EqualsAndHashCode.Exclude Reserves reserves;
    @EqualsAndHashCode.Exclude BigInteger updateBlockNumber;
    @EqualsAndHashCode.Exclude long token0LowerHash;
    @EqualsAndHashCode.Exclude long token1LowerHash;

    public Pair(String dexName, String token0, String token1) {
        this.dexName = dexName;
        this.token0 = token0;
        this.token1 = token1;
        this.reserves = new Reserves(BigInteger.ZERO, BigInteger.ZERO);
        this.updateBlockNumber = null;
        this.token0LowerHash = token0.toLowerCase().hashCode();
        this.token1LowerHash = token1.toLowerCase().hashCode();
    }

    public static long buildPairHashCode(String dexName, long token0LowerHash, long token1LowerHash) {
        return Objects.hash(dexName, token0LowerHash, token1LowerHash);
    }
}
