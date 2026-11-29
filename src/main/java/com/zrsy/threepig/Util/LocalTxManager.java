package com.zrsy.threepig.Util;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.Hash;
import org.web3j.crypto.Sign;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.rlp.RlpEncoder;
import org.web3j.rlp.RlpList;
import org.web3j.rlp.RlpString;
import org.web3j.tx.TransactionManager;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.math.BigInteger;

/**
 * A TransactionManager that signs locally and submits with eth_sendRawTransaction.
 *
 * The justitia node keeps no unlocked accounts, so the app signs itself. The node's
 * chain id is the genesis Block.Header.chainId (5777), which does not fit into the
 * byte the web3j 3.4 RawTransactionManager takes, so the EIP-155 transaction is
 * assembled here: keccak256 over rlp([nonce, gasPrice, gas, to, value, data,
 * chainId, 0, 0]), signed with the local key, v = recid + 35 + 2*chainId.
 */
public class LocalTxManager extends TransactionManager {

    private final Web3j web3j;
    private final Credentials credentials;
    private final BigInteger chainId;

    public LocalTxManager(Web3j web3j, Credentials credentials, long chainId) {
        super(web3j, credentials.getAddress());
        this.web3j = web3j;
        this.credentials = credentials;
        this.chainId = BigInteger.valueOf(chainId);
    }

    @Override
    public EthSendTransaction sendTransaction(BigInteger nonce, BigInteger gasPrice,
                                             String to, String data, BigInteger value)
            throws IOException {
        // the nonce of the account: the fork answers it, but it has to be the
        // pending one (the account may have txs in the pool)
        BigInteger pending = web3j.ethGetTransactionCount(
                credentials.getAddress(), DefaultBlockParameterName.PENDING).send().getTransactionCount();
        nonce = pending == null ? BigInteger.ZERO : pending;
        BigInteger gas = BigInteger.valueOf(3_000_000L);
        // the justitia fork settles gas at price 1 (web3j's default is 1 Gwei, which
        // would need more balance than the account has)
        gasPrice = BigInteger.ONE;
        byte[] unsigned = RlpEncoder.encode(new RlpList(
                RlpString.create(nonce),
                RlpString.create(gasPrice),
                RlpString.create(gas),
                RlpString.create(to == null ? new byte[0] : Numeric.hexStringToByteArray(to)),
                RlpString.create(value),
                RlpString.create(data == null ? new byte[0] : Numeric.hexStringToByteArray(data)),
                RlpString.create(chainId),
                RlpString.create(BigInteger.ZERO),
                RlpString.create(BigInteger.ZERO)));
        byte[] hash = Hash.sha3(unsigned);
        // the digest is already the keccak of the RLP pre-image - web3j would hash
        // it a second time, and the node's EIP-155 signer recovers keccak(pre)
        Sign.SignatureData signature = Sign.signMessage(hash, credentials.getEcKeyPair(), false);
        // web3j returns the 27/28 header byte - the recovery id is v - 27
        BigInteger recovery = BigInteger.valueOf(signature.getV() & 0xFF).subtract(BigInteger.valueOf(27));
        BigInteger v = recovery.add(BigInteger.valueOf(35))
                .add(chainId.multiply(BigInteger.valueOf(2)));
        byte[] signed = RlpEncoder.encode(new RlpList(
                RlpString.create(nonce),
                RlpString.create(gasPrice),
                RlpString.create(gas),
                RlpString.create(to == null ? new byte[0] : Numeric.hexStringToByteArray(to)),
                RlpString.create(value),
                RlpString.create(data == null ? new byte[0] : Numeric.hexStringToByteArray(data)),
                RlpString.create(v),
                RlpString.create(signature.getR()),
                RlpString.create(signature.getS())));
        String hex = Numeric.toHexString(signed);
        System.out.println("local tx: " + hex);
        EthSendTransaction sent = web3j.ethSendRawTransaction(hex).send();
        System.out.println("local tx result: " + sent.getTransactionHash() + " error=" + sent.getError());
        if (sent.getError() != null) {
            throw new IllegalStateException("node rejected the tx: " + sent.getError());
        }
        return sent;
    }
}
