package com.weiyou.mall.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * MD5 摘要工具，只用于兼容历史密码，新密码走 BCrypt 加盐。
 */
public class MD5Util {

    /** 计算字符串的 32 位小写十六进制 MD5 */
    public static String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 algorithm not found", e);
        }
    }

    /**
     * 判断存储的密码是不是历史未加盐 MD5：BCrypt 哈希以 $2a$ / $2b$ / $2y$ 开头，都不以 $2 开头即为旧格式。
     */
    public static boolean isLegacyMd5(String stored) {
        return stored != null && !stored.startsWith("$2a$")
                && !stored.startsWith("$2b$") && !stored.startsWith("$2y$");
    }
}
