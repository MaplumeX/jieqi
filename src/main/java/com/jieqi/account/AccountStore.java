package com.jieqi.account;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简化内存账号系统。PRD 3.1 允许「可本地简化账号系统」，所以不落盘也不加密。
 */
public final class AccountStore {

    private static final AccountStore INSTANCE = new AccountStore();

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    private AccountStore() {}

    public static AccountStore getInstance() { return INSTANCE; }

    public enum RegisterResult { SUCCESS, DUPLICATE }

    public RegisterResult register(String userId, String password, String nickname) {
        if (userId == null || userId.isBlank()) return RegisterResult.DUPLICATE;
        if (password == null || password.isEmpty()) return RegisterResult.DUPLICATE;
        if (nickname == null || nickname.isBlank()) return RegisterResult.DUPLICATE;
        Account acc = new Account(userId, password, nickname);
        Account prev = accounts.putIfAbsent(userId, acc);
        return prev == null ? RegisterResult.SUCCESS : RegisterResult.DUPLICATE;
    }

    public enum LoginResult { SUCCESS, NOT_FOUND, WRONG_PASSWORD }

    public static final class LoginResponse {
        public final LoginResult result;
        public final Account account;
        public LoginResponse(LoginResult result, Account account) {
            this.result = result;
            this.account = account;
        }
    }

    public LoginResponse login(String userId, String password) {
        Account acc = accounts.get(userId);
        if (acc == null) return new LoginResponse(LoginResult.NOT_FOUND, null);
        if (!acc.password().equals(password)) return new LoginResponse(LoginResult.WRONG_PASSWORD, null);
        return new LoginResponse(LoginResult.SUCCESS, acc);
    }

    public Account get(String userId) { return accounts.get(userId); }

    /** 测试用：清空账号。 */
    public void clear() { accounts.clear(); }
}
