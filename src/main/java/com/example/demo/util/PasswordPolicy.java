package com.example.demo.util;

import java.util.regex.Pattern;

public final class PasswordPolicy {
    private PasswordPolicy() {}

    private static final Pattern POLICY =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,}$");

    public static boolean isValid(String password) {
        return password != null && POLICY.matcher(password).matches();
    }
}