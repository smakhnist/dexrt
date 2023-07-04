package com.aa.dexrt.domain;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;

public enum DexInfo {
    PANCAKESWAP("0x0BFbCF9fa4f9C56B0F40a671Ad40E0805A091865",
            "0x13f4EA83D0bd40E75C8222255bc855a974568Dd4",
            "0xB048Bbc1Ee6b733FFfCFb9e9CeF7375518e25997",
            Arrays.asList(100, 500, 2500, 10000));

    @Getter
    private String factoryTokenId;

    @Getter
    private String routerTokenId;
    @Getter
    private String quoterTokenId;
    @Getter
    private List<Integer> availableFees;

    DexInfo(String factoryTokenId, String routerTokenId, String quoterTokenId, List<Integer> availableFees) {
        this.factoryTokenId = factoryTokenId;
        this.routerTokenId = routerTokenId;
        this.quoterTokenId = quoterTokenId;
        this.availableFees = availableFees;
    }
}
