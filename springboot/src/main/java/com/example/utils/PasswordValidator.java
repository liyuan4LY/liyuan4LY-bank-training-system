package com.example.utils;

import java.util.regex.Pattern;

/**
 * 密码校验工具类
 * 规则：密码可由数字、大写英文字母、小写英文字母、特殊字符组成，
 *       至少包含两种类型，长度要求8-16位字符。
 */
public class PasswordValidator {

    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern UPPER = Pattern.compile("[A-Z]");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern SPECIAL = Pattern.compile("[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?~`]");

    private PasswordValidator() {
    }

    /**
     * 校验密码是否符合规则
     *
     * @param password 待校验密码
     * @return null 表示合法；非 null 为错误提示
     */
    public static String validate(String password) {
        if (password == null || password.trim().isEmpty()) {
            return "密码不能为空";
        }
        if (password.length() < 8 || password.length() > 16) {
            return "密码长度必须为8-16位";
        }

        int typeCount = 0;
        if (DIGIT.matcher(password).find()) typeCount++;
        if (UPPER.matcher(password).find()) typeCount++;
        if (LOWER.matcher(password).find()) typeCount++;
        if (SPECIAL.matcher(password).find()) typeCount++;

        if (typeCount < 2) {
            return "密码至少包含数字、大写字母、小写字母、特殊字符中的两种";
        }
        return null;
    }

    /**
     * 校验密码，不合法时抛出异常
     */
    public static void validateOrThrow(String password) {
        String error = validate(password);
        if (error != null) {
            throw new com.example.exception.CustomException(error);
        }
    }
}
