package com.lyh.collegenavigation.common;

import com.lyh.collegenavigation.entity.User;

public final class ProfileValidator {
    private ProfileValidator() {
    }

    public static void validate(User user) {
        length(user.getUsername(), 10, "用户名", true);
        length(user.getPhone(), 20, "电话", false);
        length(user.getEmail(), 20, "邮箱", false);
        length(user.getSex(), 10, "性别", false);
        length(user.getIdentify(), 10, "身份", false);
    }

    private static void length(String value, int max, String label, boolean required) {
        if ((required && (value == null || value.trim().isEmpty()))
                || (value != null && value.codePointCount(0, value.length()) > max)) {
            throw new IllegalArgumentException(label + "为空或超过长度限制");
        }
    }
}
