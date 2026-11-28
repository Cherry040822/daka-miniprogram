package com.daka.common;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 从请求里取 openid。
 * 云托管会自动注入 x-wx-openid 头；本地调试用 X-Debug-Openid 兜底。
 */
public final class Openids {

    private Openids() {
    }

    public static String from(HttpServletRequest request) {
        String openid = request.getHeader("x-wx-openid");
        if (openid == null || openid.isBlank()) {
            openid = request.getHeader("X-Debug-Openid");
        }
        if (openid == null || openid.isBlank()) {
            throw new BizException(401, "未获取到用户身份，请在微信内打开");
        }
        return openid.trim();
    }
}
