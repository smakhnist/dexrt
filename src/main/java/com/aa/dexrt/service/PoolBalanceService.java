package com.aa.dexrt.service;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.repository.PoolsRepository;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.price.service.QuoteCurrencyHelper;
import com.aa.dexrt.service.price.service.entities.Pool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.tx.gas.StaticGasProvider;

import javax.annotation.PostConstruct;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PoolBalanceService {

    private static final int UPDATE_PRICES_CACHE_MS = 600000; // 10 minutes

    private Web3j web3j;
    private Credentials credentials;
    private StaticGasProvider staticGasProvider;

    private final TokenInfoService tokenInfoService;

    @Value("${blockchain.node.url}")
    private String NODE_URL;

    @Value("${blockchain.node.authorization.login}")
    private String NODE_AUTHORIZATION_LOGIN;

    @Value("${blockchain.node.authorization.password}")
    private String NODE_AUTHORIZATION_PASSWORD;

    @Value("${blockchain.node.wallet.private.key}")
    private String WALLET_PRIVATE_KEY;

    private final PoolsRepository poolsRepository;

    private final QuoteCurrencyHelper quoteCurrencyHelper;

    private Map<Long, Double> poolHashToAmountUsd = new HashMap<>();

    private boolean isRunning = false;


    public void start() {
        isRunning = true;
    }

    public void stop() {
        isRunning = false;
        poolHashToAmountUsd.clear();
    }

    @Scheduled(fixedDelay = UPDATE_PRICES_CACHE_MS, initialDelay = UPDATE_PRICES_CACHE_MS)
    private void schedule() {
        if (isRunning) {
            updateBalances();
        }
    }

    public void updateBalances() {
        List<Pool> pools = poolsRepository.findAll();
        for (Pool pool : pools) {
            if (pool.isExists()) {
                try {
                    BigInteger currencyBalanceWei = tokenInfoService.getCoinAbi(pool.getCurrencyTokenId()).balanceOf(pool.getPoolTokenId()).send();
                    double currencyBalance = BlockchainUtils.fromWei(currencyBalanceWei, tokenInfoService.getTokenInfo(pool.getCurrencyTokenId()).getDecimals());

                    double currencyBalanceInUsd = currencyBalance * quoteCurrencyHelper.getQuoteCurrencyPrice(tokenInfoService.getTokenInfo(pool.getCurrencyTokenId()).getSymbol());

                    poolHashToAmountUsd.put(pool.getHash1(), currencyBalanceInUsd);
                    poolHashToAmountUsd.put(pool.getHash2(), currencyBalanceInUsd);

                } catch (Exception e) {
                    throw new RuntimeException("Error during update pool balance", e);
                }
            }
        }

        log.info("Balances updated");

    }

    public double getPoolCurrencyAmountInUsd(Long poolHash) {
        return poolHashToAmountUsd.get(poolHash);
    }

}
