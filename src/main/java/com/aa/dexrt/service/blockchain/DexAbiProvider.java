package com.aa.dexrt.service.blockchain;

import java.util.HashMap;
import java.util.Map;

import com.aa.dexrt.service.blockchain.abi.DexAbi;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

public class DexAbiProvider {

    private final Credentials credentials;
    private final StaticGasProvider staticGasProvider;
    private final Web3j web3j;
    private final Map<String, DexAbi> dexAbiMap = new HashMap<>();

    public DexAbiProvider(Web3j web3j, Credentials credentials, StaticGasProvider staticGasProvider) {
        this.web3j = web3j;
        this.credentials = credentials;
        this.staticGasProvider = staticGasProvider;
    }

    public DexAbi get(String dexTokenId) {
        if (!dexAbiMap.containsKey(dexTokenId)) {
            dexAbiMap.put(dexTokenId, DexAbi.load(dexTokenId, web3j, credentials, staticGasProvider));
        }
        return dexAbiMap.get(dexTokenId);
    }
}
