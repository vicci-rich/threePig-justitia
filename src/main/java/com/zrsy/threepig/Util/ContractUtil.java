package com.zrsy.threepig.Util;


import com.zrsy.threepig.Contract.PIG.Pig;
import com.zrsy.threepig.Contract.RBAC.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.web3j.protocol.Web3j;

import org.web3j.protocol.admin.Admin;
import org.web3j.protocol.admin.methods.response.NewAccountIdentifier;
import org.web3j.protocol.http.HttpService;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.WalletUtils;
import org.web3j.tx.ClientTransactionManager;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;
import org.web3j.tx.gas.DefaultGasProvider;

import java.io.IOException;

/**
 * 智能合约工具类，直接引入合约
 */
@Component
public class ContractUtil {

    @Value("${web3_url}")
    private String web3_url;
    @Value("${Pig_address}")
    private  String Pig_address;
    @Value("${User_address}")
    private String  User_address;
    @Value("${account_address}")
    private String account_address;

    @Value("${local_keypath}")
    private String local_keypath;

    public Pig PigLoad(){
        Web3j web3j=Web3j.build(new HttpService(web3_url));
        TransactionManager clientTransactionManager=localTransactionManager(web3j) ;
        ContractGasProvider contractGasProvider=new DefaultGasProvider();
        return  Pig.load(Pig_address,web3j,clientTransactionManager,contractGasProvider.getGasPrice(),contractGasProvider.getGasLimit());
    }

    public Pig PigLoad(String accountAddress){
        Web3j web3j=Web3j.build(new HttpService(web3_url));
        TransactionManager clientTransactionManager=localTransactionManager(web3j) ;
        ContractGasProvider contractGasProvider=new DefaultGasProvider();
        return  Pig.load(Pig_address,web3j,clientTransactionManager,contractGasProvider.getGasPrice(),contractGasProvider.getGasLimit());
    }

    public User UserLoad(){
        Web3j web3j=Web3j.build(new HttpService(web3_url));
        TransactionManager clientTransactionManager=localTransactionManager(web3j) ;
        ContractGasProvider contractGasProvider=new DefaultGasProvider();
        return  User.load(User_address,web3j,clientTransactionManager,contractGasProvider.getGasPrice(),contractGasProvider.getGasLimit());
    }

    public User UserLoad(String accountaddress){
        Web3j web3j=Web3j.build(new HttpService(web3_url));
        TransactionManager clientTransactionManager=new ClientTransactionManager(web3j,accountaddress) ;
        ContractGasProvider contractGasProvider=new DefaultGasProvider();
        return  User.load(User_address,web3j,clientTransactionManager,contractGasProvider.getGasPrice(),contractGasProvider.getGasLimit());
    }

    /**
     * The justitia node keeps no unlocked accounts, so a contract that has to be
     * called by another account signs with that account's key: the keystore file of
     * the account is read with its password.
     */
    public User UserLoad(String accountaddress, String password){
        Web3j web3j=Web3j.build(new HttpService(web3_url));
        TransactionManager clientTransactionManager=localTransactionManager(web3j, keystoreFile(accountaddress), password) ;
        ContractGasProvider contractGasProvider=new DefaultGasProvider();
        return  User.load(User_address,web3j,clientTransactionManager,contractGasProvider.getGasPrice(),contractGasProvider.getGasLimit());
    }

    private String keystoreFile(String accountaddress){
        java.io.File dir = new java.io.File(local_keypath + accountaddress);
        java.io.File[] files = dir.listFiles();
        if (files != null) {
            for (java.io.File f : files) {
                if (f.getName().startsWith("UTC--")) {
                    return f.getAbsolutePath();
                }
            }
        }
        throw new IllegalStateException("no keystore file for " + accountaddress);
    }

    /**
     * The justitia node keeps no unlocked accounts, so the app signs locally with its
     * own keystore (the chain id is the node's genesis chain id).
     */
    /**
     * The justitia node keeps no unlocked accounts, so the app signs locally with the
     * key it was given (app.privateKey / keystore/app.key, 32-byte hex).
     */
    private TransactionManager localTransactionManager(Web3j web3j, String keystoreFile, String password){
        try {
            Credentials credentials = WalletUtils.loadCredentials(password, keystoreFile);
            return new LocalTxManager(web3j, credentials, 5777);
        } catch (Exception e) {
            e.printStackTrace();
            throw new IllegalStateException("cannot load the keystore file " + keystoreFile + ": " + e, e);
        }
    }

    private TransactionManager localTransactionManager(Web3j web3j){
        try {
            String key = System.getProperty("app.privateKey");
            if (key == null || key.isEmpty()) {
                java.nio.file.Path path = java.nio.file.Paths.get(System.getProperty("app.keyFile",
                        "keystore/app.key"));
                key = new String(java.nio.file.Files.readAllBytes(path), "UTF-8").trim();
            }
            Credentials credentials = Credentials.create(
                    org.web3j.crypto.ECKeyPair.create(new java.math.BigInteger(key, 16)));
            return new LocalTxManager(web3j, credentials, 5777);
        } catch (Exception e) {
            e.printStackTrace();
            throw new IllegalStateException("cannot load the app key: " + e, e);
        }
    }

    public static void main(String[] args) throws IOException {
        Admin web3j= Admin.build(new HttpService("http://192.168.85.134:8545"));
        NewAccountIdentifier newAccountIdentifier=web3j.personalNewAccount("22345678").send();
        System.out.println(newAccountIdentifier.getAccountId());
    }
}