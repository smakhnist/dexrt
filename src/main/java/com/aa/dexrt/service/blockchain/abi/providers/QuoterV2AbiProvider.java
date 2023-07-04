package com.aa.dexrt.service.blockchain.abi.providers;

import com.aa.dexrt.service.blockchain.abi.QuoterV2Abi;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

import java.util.HashMap;
import java.util.Map;

public class QuoterV2AbiProvider {
    private final Credentials credentials;
    private final StaticGasProvider staticGasProvider;
    private final Web3j web3j;
    private final Map<String, QuoterV2Abi> quoterV2AbiMap = new HashMap<>();

    public QuoterV2AbiProvider(Web3j web3j, Credentials credentials, StaticGasProvider staticGasProvider) {
        this.web3j = web3j;
        this.credentials = credentials;
        this.staticGasProvider = staticGasProvider;
    }

    public QuoterV2Abi get(String quoterTokenId) {
        if (!quoterV2AbiMap.containsKey(quoterTokenId)) {
            QuoterV2Abi quoterV2Abi = QuoterV2Abi.load(quoterTokenId, web3j, credentials, staticGasProvider);
            quoterV2AbiMap.put(quoterTokenId, quoterV2Abi);
        }
        return quoterV2AbiMap.get(quoterTokenId);
    }
}
