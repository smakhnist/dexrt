package com.aa.dexrt.domain;

public enum Dex {
    PANCAKESWAP("pancake");

    private final String[] aliases;

    Dex(String... aliases) {
        this.aliases = aliases;
    }

    public static Dex fromString(String dexString){
        for (Dex dex : values()){
            if (dex.name().equalsIgnoreCase(dexString)){
                return dex;
            }
            for (String alias : dex.aliases){
                if (alias.equalsIgnoreCase(dexString)){
                    return dex;
                }
            }
        }
        throw new IllegalStateException(String.format("Unsupported DEX '%s'", dexString));
    }
}
