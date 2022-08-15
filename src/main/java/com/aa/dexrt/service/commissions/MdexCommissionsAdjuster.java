package com.aa.dexrt.service.commissions;

import com.aa.dexrt.domain.DexCommissions;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.service.blockchain.abi.MdexFactoryAbi;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

import java.math.BigInteger;

public class MdexCommissionsAdjuster implements IDexCommissionsAdjuster{

    private MdexFactoryAbi mdexFactoryAbi;


    public MdexCommissionsAdjuster(Web3j web3j, Credentials credentials, StaticGasProvider staticGasProvider) {
        mdexFactoryAbi = MdexFactoryAbi.load(DexInfo.MDEX.getFactoryContractTokenId(), web3j, credentials, staticGasProvider);
    }
    @Override
    public DexCommissions adjustDexCommissions(DexCommissions dexCommissions, String pairId) {
        BigInteger pairFees;
        try {
            pairFees = mdexFactoryAbi.getPairFees(pairId).send();
        } catch (Exception e) {
            throw new RuntimeException("Can't get swap fee for mdex pair", e);
        }
        return new DexCommissions(dexCommissions.getDexFeeValue() - pairFees.intValue(), dexCommissions.getDexFeeBase());
    }
}
