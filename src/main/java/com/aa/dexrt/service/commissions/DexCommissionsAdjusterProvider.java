package com.aa.dexrt.service.commissions;

import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

import javax.annotation.PostConstruct;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@Service
public class DexCommissionsAdjusterProvider {
    @Value("${blockchain.node.url}")
    private String NODE_URL;

    @Value("${blockchain.node.authorization.login}")
    private String NODE_AUTHORIZATION_LOGIN;

    @Value("${blockchain.node.authorization.password}")
    private String NODE_AUTHORIZATION_PASSWORD;

    @Value("${blockchain.node.wallet.private.key}")
    private String WALLET_PRIVATE_KEY;

    private Credentials credentials;
    private StaticGasProvider staticGasProvider;
    private Web3j web3j;

    private final Map<DexInfo, IDexCommissionsAdjuster> dexToCommissionsCalculatorMap = new HashMap<>();

    @PostConstruct
    private void postConstruct() {
        web3j = Web3j.build(BlockchainUtils.getWeb3jService(NODE_URL, NODE_AUTHORIZATION_LOGIN, NODE_AUTHORIZATION_PASSWORD));
        credentials = Credentials.create(WALLET_PRIVATE_KEY);
        staticGasProvider = new StaticGasProvider(BigInteger.valueOf(0), BigInteger.valueOf(0));
    }


    public IDexCommissionsAdjuster getCommissionsCalculator(DexInfo dexInfo) {
        if (!dexToCommissionsCalculatorMap.containsKey(dexInfo)) {
            IDexCommissionsAdjuster dexCommissionsCalculator;
            switch (dexInfo) {
                case BISWAP:
                    dexCommissionsCalculator = new BiswapCommissionsAdjuster(web3j, credentials, staticGasProvider);
                    break;
                case MDEX:
                    dexCommissionsCalculator = new MdexCommissionsAdjuster(web3j, credentials, staticGasProvider);
                    break;
                default:
                    dexCommissionsCalculator = new DefaultDexCommissionsAdjuster();
            }

            dexToCommissionsCalculatorMap.put(dexInfo, dexCommissionsCalculator);
        }
        return dexToCommissionsCalculatorMap.get(dexInfo);
    }
}
