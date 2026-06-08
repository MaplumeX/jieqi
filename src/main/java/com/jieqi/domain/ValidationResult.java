package com.jieqi.domain;

public record ValidationResult(boolean valid, String reason) {
    public static ValidationResult ok() {
        return new ValidationResult(true, "");
    }

    public static ValidationResult invalid(String reason) {
        return new ValidationResult(false, reason);
    }
}
