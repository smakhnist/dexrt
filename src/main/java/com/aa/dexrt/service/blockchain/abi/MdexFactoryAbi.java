package com.aa.dexrt.service.blockchain.abi;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.DynamicArray;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.RemoteFunctionCall;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tuples.generated.Tuple2;
import org.web3j.tx.Contract;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;

/**
 * <p>Auto generated code.
 * <p><strong>Do not modify!</strong>
 * <p>Please use the <a href="https://docs.web3j.io/command_line.html">web3j command line tools</a>,
 * or the org.web3j.codegen.SolidityFunctionWrapperGenerator in the 
 * <a href="https://github.com/web3j/web3j/tree/master/codegen">codegen module</a> to update.
 *
 * <p>Generated with web3j version 1.4.1.
 */
@SuppressWarnings("rawtypes")
public class MdexFactoryAbi extends Contract {
    public static final String BINARY = "Bin file was not provided";

    public static final String FUNC_FEE_RATE_DENOMINATOR = "FEE_RATE_DENOMINATOR";

    public static final String FUNC_ADDPAIR = "addPair";

    public static final String FUNC_ALLPAIRS = "allPairs";

    public static final String FUNC_ALLPAIRSLENGTH = "allPairsLength";

    public static final String FUNC_CREATEPAIR = "createPair";

    public static final String FUNC_DELPAIR = "delPair";

    public static final String FUNC_FEERATENUMERATOR = "feeRateNumerator";

    public static final String FUNC_FEETO = "feeTo";

    public static final String FUNC_FEETORATE = "feeToRate";

    public static final String FUNC_FEETOSETTER = "feeToSetter";

    public static final String FUNC_GETAMOUNTIN = "getAmountIn";

    public static final String FUNC_GETAMOUNTOUT = "getAmountOut";

    public static final String FUNC_GETAMOUNTSIN = "getAmountsIn";

    public static final String FUNC_GETAMOUNTSOUT = "getAmountsOut";

    public static final String FUNC_GETPAIR = "getPair";

    public static final String FUNC_GETPAIRFEES = "getPairFees";

    public static final String FUNC_GETPAIRRATE = "getPairRate";

    public static final String FUNC_GETRESERVES = "getReserves";

    public static final String FUNC_GETSUPPORTLISTLENGTH = "getSupportListLength";

    public static final String FUNC_GETSUPPORTPAIR = "getSupportPair";

    public static final String FUNC_INITCODEHASH = "initCodeHash";

    public static final String FUNC_ISSUPPORTPAIR = "isSupportPair";

    public static final String FUNC_PAIRFEETORATE = "pairFeeToRate";

    public static final String FUNC_PAIRFEES = "pairFees";

    public static final String FUNC_PAIRFOR = "pairFor";

    public static final String FUNC_QUOTE = "quote";

    public static final String FUNC_SETDEFAULTFEETORATE = "setDefaultFeeToRate";

    public static final String FUNC_SETFEERATENUMERATOR = "setFeeRateNumerator";

    public static final String FUNC_SETFEETO = "setFeeTo";

    public static final String FUNC_SETFEETOSETTER = "setFeeToSetter";

    public static final String FUNC_SETPAIRFEETORATE = "setPairFeeToRate";

    public static final String FUNC_SETPAIRFEES = "setPairFees";

    public static final String FUNC_SORTTOKENS = "sortTokens";

    @Deprecated
    protected MdexFactoryAbi(String contractAddress, Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    protected MdexFactoryAbi(String contractAddress, Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, credentials, contractGasProvider);
    }

    @Deprecated
    protected MdexFactoryAbi(String contractAddress, Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    protected MdexFactoryAbi(String contractAddress, Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public RemoteFunctionCall<BigInteger> FEE_RATE_DENOMINATOR() {
        final Function function = new Function(FUNC_FEE_RATE_DENOMINATOR, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<TransactionReceipt> addPair(String pair) {
        final Function function = new Function(
                FUNC_ADDPAIR, 
                Arrays.<Type>asList(new Address(160, pair)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<String> allPairs(BigInteger param0) {
        final Function function = new Function(FUNC_ALLPAIRS, 
                Arrays.<Type>asList(new Uint256(param0)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}));
        return executeRemoteCallSingleValueReturn(function, String.class);
    }

    public RemoteFunctionCall<BigInteger> allPairsLength() {
        final Function function = new Function(FUNC_ALLPAIRSLENGTH, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<TransactionReceipt> createPair(String tokenA, String tokenB) {
        final Function function = new Function(
                FUNC_CREATEPAIR, 
                Arrays.<Type>asList(new Address(160, tokenA),
                new Address(160, tokenB)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt> delPair(String pair) {
        final Function function = new Function(
                FUNC_DELPAIR, 
                Arrays.<Type>asList(new Address(160, pair)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<BigInteger> feeRateNumerator() {
        final Function function = new Function(FUNC_FEERATENUMERATOR, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<String> feeTo() {
        final Function function = new Function(FUNC_FEETO, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}));
        return executeRemoteCallSingleValueReturn(function, String.class);
    }

    public RemoteFunctionCall<BigInteger> feeToRate() {
        final Function function = new Function(FUNC_FEETORATE, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<String> feeToSetter() {
        final Function function = new Function(FUNC_FEETOSETTER, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}));
        return executeRemoteCallSingleValueReturn(function, String.class);
    }

    public RemoteFunctionCall<BigInteger> getAmountIn(BigInteger amountOut, BigInteger reserveIn, BigInteger reserveOut, String token0, String token1) {
        final Function function = new Function(FUNC_GETAMOUNTIN, 
                Arrays.<Type>asList(new Uint256(amountOut),
                new Uint256(reserveIn),
                new Uint256(reserveOut),
                new Address(160, token0),
                new Address(160, token1)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<BigInteger> getAmountOut(BigInteger amountIn, BigInteger reserveIn, BigInteger reserveOut, String token0, String token1) {
        final Function function = new Function(FUNC_GETAMOUNTOUT, 
                Arrays.<Type>asList(new Uint256(amountIn),
                new Uint256(reserveIn),
                new Uint256(reserveOut),
                new Address(160, token0),
                new Address(160, token1)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<List> getAmountsIn(BigInteger amountOut, List<String> path) {
        final Function function = new Function(FUNC_GETAMOUNTSIN, 
                Arrays.<Type>asList(new Uint256(amountOut),
                new DynamicArray<Address>(
                        Address.class,
                        org.web3j.abi.Utils.typeMap(path, Address.class))),
                Arrays.<TypeReference<?>>asList(new TypeReference<DynamicArray<Uint256>>() {}));
        return new RemoteFunctionCall<List>(function,
                new Callable<List>() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public List call() throws Exception {
                        List<Type> result = (List<Type>) executeCallSingleValueReturn(function, List.class);
                        return convertToNative(result);
                    }
                });
    }

    public RemoteFunctionCall<List> getAmountsOut(BigInteger amountIn, List<String> path) {
        final Function function = new Function(FUNC_GETAMOUNTSOUT, 
                Arrays.<Type>asList(new Uint256(amountIn),
                new DynamicArray<Address>(
                        Address.class,
                        org.web3j.abi.Utils.typeMap(path, Address.class))),
                Arrays.<TypeReference<?>>asList(new TypeReference<DynamicArray<Uint256>>() {}));
        return new RemoteFunctionCall<List>(function,
                new Callable<List>() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public List call() throws Exception {
                        List<Type> result = (List<Type>) executeCallSingleValueReturn(function, List.class);
                        return convertToNative(result);
                    }
                });
    }

    public RemoteFunctionCall<String> getPair(String param0, String param1) {
        final Function function = new Function(FUNC_GETPAIR, 
                Arrays.<Type>asList(new Address(160, param0),
                new Address(160, param1)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}));
        return executeRemoteCallSingleValueReturn(function, String.class);
    }

    public RemoteFunctionCall<BigInteger> getPairFees(String pair) {
        final Function function = new Function(FUNC_GETPAIRFEES, 
                Arrays.<Type>asList(new Address(160, pair)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<BigInteger> getPairRate(String pair) {
        final Function function = new Function(FUNC_GETPAIRRATE, 
                Arrays.<Type>asList(new Address(160, pair)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<Tuple2<BigInteger, BigInteger>> getReserves(String tokenA, String tokenB) {
        final Function function = new Function(FUNC_GETRESERVES, 
                Arrays.<Type>asList(new Address(160, tokenA),
                new Address(160, tokenB)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}, new TypeReference<Uint256>() {}));
        return new RemoteFunctionCall<Tuple2<BigInteger, BigInteger>>(function,
                new Callable<Tuple2<BigInteger, BigInteger>>() {
                    @Override
                    public Tuple2<BigInteger, BigInteger> call() throws Exception {
                        List<Type> results = executeCallMultipleValueReturn(function);
                        return new Tuple2<BigInteger, BigInteger>(
                                (BigInteger) results.get(0).getValue(), 
                                (BigInteger) results.get(1).getValue());
                    }
                });
    }

    public RemoteFunctionCall<BigInteger> getSupportListLength() {
        final Function function = new Function(FUNC_GETSUPPORTLISTLENGTH, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<String> getSupportPair(BigInteger index) {
        final Function function = new Function(FUNC_GETSUPPORTPAIR, 
                Arrays.<Type>asList(new Uint256(index)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}));
        return executeRemoteCallSingleValueReturn(function, String.class);
    }

    public RemoteFunctionCall<byte[]> initCodeHash() {
        final Function function = new Function(FUNC_INITCODEHASH, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Bytes32>() {}));
        return executeRemoteCallSingleValueReturn(function, byte[].class);
    }

    public RemoteFunctionCall<Boolean> isSupportPair(String pair) {
        final Function function = new Function(FUNC_ISSUPPORTPAIR, 
                Arrays.<Type>asList(new Address(160, pair)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Bool>() {}));
        return executeRemoteCallSingleValueReturn(function, Boolean.class);
    }

    public RemoteFunctionCall<BigInteger> pairFeeToRate(String param0) {
        final Function function = new Function(FUNC_PAIRFEETORATE, 
                Arrays.<Type>asList(new Address(160, param0)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<BigInteger> pairFees(String param0) {
        final Function function = new Function(FUNC_PAIRFEES, 
                Arrays.<Type>asList(new Address(160, param0)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<String> pairFor(String tokenA, String tokenB) {
        final Function function = new Function(FUNC_PAIRFOR, 
                Arrays.<Type>asList(new Address(160, tokenA),
                new Address(160, tokenB)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}));
        return executeRemoteCallSingleValueReturn(function, String.class);
    }

    public RemoteFunctionCall<BigInteger> quote(BigInteger amountA, BigInteger reserveA, BigInteger reserveB) {
        final Function function = new Function(FUNC_QUOTE, 
                Arrays.<Type>asList(new Uint256(amountA),
                new Uint256(reserveA),
                new Uint256(reserveB)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    public RemoteFunctionCall<TransactionReceipt> setDefaultFeeToRate(BigInteger rate) {
        final Function function = new Function(
                FUNC_SETDEFAULTFEETORATE, 
                Arrays.<Type>asList(new Uint256(rate)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt> setFeeRateNumerator(BigInteger _feeRateNumerator) {
        final Function function = new Function(
                FUNC_SETFEERATENUMERATOR, 
                Arrays.<Type>asList(new Uint256(_feeRateNumerator)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt> setFeeTo(String _feeTo) {
        final Function function = new Function(
                FUNC_SETFEETO, 
                Arrays.<Type>asList(new Address(160, _feeTo)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt> setFeeToSetter(String _feeToSetter) {
        final Function function = new Function(
                FUNC_SETFEETOSETTER, 
                Arrays.<Type>asList(new Address(160, _feeToSetter)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt> setPairFeeToRate(String pair, BigInteger rate) {
        final Function function = new Function(
                FUNC_SETPAIRFEETORATE, 
                Arrays.<Type>asList(new Address(160, pair),
                new Uint256(rate)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt> setPairFees(String pair, BigInteger fee) {
        final Function function = new Function(
                FUNC_SETPAIRFEES, 
                Arrays.<Type>asList(new Address(160, pair),
                new Uint256(fee)),
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<Tuple2<String, String>> sortTokens(String tokenA, String tokenB) {
        final Function function = new Function(FUNC_SORTTOKENS, 
                Arrays.<Type>asList(new Address(160, tokenA),
                new Address(160, tokenB)),
                Arrays.<TypeReference<?>>asList(new TypeReference<Address>() {}, new TypeReference<Address>() {}));
        return new RemoteFunctionCall<Tuple2<String, String>>(function,
                new Callable<Tuple2<String, String>>() {
                    @Override
                    public Tuple2<String, String> call() throws Exception {
                        List<Type> results = executeCallMultipleValueReturn(function);
                        return new Tuple2<String, String>(
                                (String) results.get(0).getValue(), 
                                (String) results.get(1).getValue());
                    }
                });
    }

    @Deprecated
    public static MdexFactoryAbi load(String contractAddress, Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        return new MdexFactoryAbi(contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    @Deprecated
    public static MdexFactoryAbi load(String contractAddress, Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return new MdexFactoryAbi(contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    public static MdexFactoryAbi load(String contractAddress, Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        return new MdexFactoryAbi(contractAddress, web3j, credentials, contractGasProvider);
    }

    public static MdexFactoryAbi load(String contractAddress, Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return new MdexFactoryAbi(contractAddress, web3j, transactionManager, contractGasProvider);
    }
}
