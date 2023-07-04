package com.aa.dexrt.service.blockchain.abi.providers;

import com.aa.dexrt.service.blockchain.abi.DexRouterAbi;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

import java.util.HashMap;
import java.util.Map;

public class DexRouterAbiProvider {

    private final Credentials credentials;
    private final StaticGasProvider staticGasProvider;
    private final Web3j web3j;
    private final Map<String, DexRouterAbi> routerAbiMap = new HashMap<>();

    public DexRouterAbiProvider(Web3j web3j, Credentials credentials, StaticGasProvider staticGasProvider) {
        this.web3j = web3j;
        this.credentials = credentials;
        this.staticGasProvider = staticGasProvider;
    }

    public DexRouterAbi get(String factoryTokenId) {
        if (!routerAbiMap.containsKey(factoryTokenId)) {
            DexRouterAbi dexRouterAbi = DexRouterAbi.load(factoryTokenId, web3j, credentials, staticGasProvider);
            routerAbiMap.put(factoryTokenId, dexRouterAbi);
        }
        return routerAbiMap.get(factoryTokenId);
    }
}
