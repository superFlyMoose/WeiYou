package com.weiyou.mall.common;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * 评论内容 XSS 净化，只放行基础排版和链接标签，剥离 script、事件属性等危险内容，
 * 评论入库后要在前端渲染，不处理会有存储型 XSS。
 */
public final class HtmlSanitizer {

    private HtmlSanitizer() {
    }

    /** 过滤危险标签，null 入参返回空串 */
    public static String sanitize(String html) {
        if (html == null) {
            return "";
        }
        return Jsoup.clean(html, Safelist.basic());
    }
}
