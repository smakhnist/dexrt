package com.aa.dexrt.service.price.service;

import com.aa.dexrt.domain.DexInfo;
import org.web3j.crypto.Hash;
import org.web3j.crypto.Keys;
import org.web3j.utils.Numeric;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class BlockchainPriceServiceUtils {

    public static <T> List<List<T>> generatePaths(List<T> input, int maxLen) {
        List<List<T>> result = new ArrayList<>();
        combinations(maxLen, input, result);
        return result;
    }

    private static <T> void combinations(int maxLen, List<T> input, List<List<T>> result) {
        int numArrays = (int) Math.pow(input.size(), maxLen);

        for (int i = 0; i < numArrays; i++) {
            result.add(new ArrayList<>());
        }
        for (int j = 0; j < maxLen; j++) {
            int period = (int) Math.pow(input.size(), maxLen - j - 1);
            for (int i = 0; i < numArrays; i++) {
                List<T> current = result.get(i);
                int index = i / period % input.size();
                if (!current.contains(input.get(index))) {
                    current.add(j, input.get(index));
                }
            }
        }
    }

    public static String pairFor(String tokenA, String tokenB, DexInfo dexInfo) {
        List<String> tokens = sortTokens(tokenA, tokenB);
        StringBuilder packed = new StringBuilder();
        packed.append("ff");
        packed.append(Numeric.cleanHexPrefix(dexInfo.getFactoryContractTokenId()));
        packed.append(Numeric.cleanHexPrefix(Hash.sha3(Numeric.cleanHexPrefix(tokens.get(0) + Numeric.cleanHexPrefix(tokens.get(1))))));
        packed.append(Numeric.cleanHexPrefix(dexInfo.getPairInitHash()));

        return Keys.toChecksumAddress(Numeric.prependHexPrefix(Numeric.cleanHexPrefix(Hash.sha3(packed.toString())).substring(24)));
    }

    public static List<String> sortTokens(String tokenA, String tokenB) {
        List<String> tokens = Arrays.asList(Keys.toChecksumAddress(tokenA), Keys.toChecksumAddress(tokenB));
        if (Numeric.decodeQuantity(tokenA).compareTo(Numeric.decodeQuantity(tokenB)) >= 0) {
            Collections.reverse(tokens);
        }
        return tokens;
    }
}
