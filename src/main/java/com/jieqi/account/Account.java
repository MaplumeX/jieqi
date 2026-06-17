package com.jieqi.account;

import java.util.Objects;

/**
 * 账号记录。密码以明文保存仅用于本地简化账号系统（PRD 允许简化）。
 */
public record Account(String userId, String password, String nickname) {
    public Account {
        Objects.requireNonNull(userId);
        Objects.requireNonNull(password);
        Objects.requireNonNull(nickname);
    }
}
