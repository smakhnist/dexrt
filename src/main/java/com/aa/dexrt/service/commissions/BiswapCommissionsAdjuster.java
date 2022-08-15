package com.aa.dexrt.service.commissions;

import com.aa.dexrt.domain.DexCommissions;
import com.aa.dexrt.service.blockchain.abi.PairAbi;
import com.aa.dexrt.service.blockchain.abi.providers.PairAbiProvider;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

import java.math.BigInteger;


public class BiswapCommissionsAdjuster implements IDexCommissionsAdjuster {

    private PairAbiProvider pairAbiProvider;

    public BiswapCommissionsAdjuster(Web3j web3j, Credentials credentials, StaticGasProvider staticGasProvider) {
         pairAbiProvider = new PairAbiProvider(web3j, credentials, staticGasProvider);

    }

    @Override
    public DexCommissions adjustDexCommissions(DexCommissions dexCommissions, String pairId) {
        PairAbi pairAbi = pairAbiProvider.get(pairId);
        BigInteger swapFee;
        try {
            swapFee = pairAbi.swapFee().send();
        } catch (Exception e) {
            throw new RuntimeException("Can't get swap fee for biswap pair", e);
        }
        return new DexCommissions(dexCommissions.getDexFeeValue() - swapFee.intValue(), dexCommissions.getDexFeeBase());
    }
}
