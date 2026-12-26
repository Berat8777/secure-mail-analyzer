package com.mailanalyzer.service;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    private static final int MIN_LENGTH = 8;
    /** BCrypt bundan sonraki baytları okuyamaz. */
    private static final int MAX_BYTES = 72;

    public static final String RULE = "Şifre en az 8, en fazla 72 karakter olmalıdır.";

    private PasswordPolicy() {
    }

    public static boolean isAcceptable(String password) {
        return password != null
                && !password.isBlank()
                && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
