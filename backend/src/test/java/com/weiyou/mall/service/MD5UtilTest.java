package com.weiyou.mall.service;

import com.weiyou.mall.util.MD5Util;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MD5Util 单元测试，验证摘要计算和历史 MD5 格式判定。
 */
class MD5UtilTest {

    @Test
    void md5Is32HexAndDeterministic() {
        String h1 = MD5Util.md5("123456");
        String h2 = MD5Util.md5("123456");
        assertEquals(32, h1.length());
        assertEquals(h1, h2);
        assertNotEquals(MD5Util.md5("123457"), h1);
    }

    @Test
    void isLegacyMd5TrueForLegacyHex() {
        // 历史未加盐 MD5（32 位 hex，无 $ 前缀）应识别为待迁移
        assertTrue(MD5Util.isLegacyMd5(MD5Util.md5("123456")));
    }

    @Test
    void isLegacyMd5FalseForBcrypt() {
        assertFalse(MD5Util.isLegacyMd5("$2a$10$abcdefghijklmnopqrstuv"));
        assertFalse(MD5Util.isLegacyMd5("$2b$10$abcdefghijklmnopqrstuv"));
        assertFalse(MD5Util.isLegacyMd5("$2y$10$abcdefghijklmnopqrstuv"));
    }

    @Test
    void isLegacyMd5FalseForNull() {
        // null 不能当作旧 MD5，否则登录 NPE；必须返回 false
        assertFalse(MD5Util.isLegacyMd5(null));
    }
}
