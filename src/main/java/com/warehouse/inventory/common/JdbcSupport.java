package com.warehouse.inventory.common;

import org.springframework.jdbc.support.KeyHolder;

import java.util.Map;

public final class JdbcSupport {
    private JdbcSupport() {
    }

    public static long generatedId(KeyHolder keyHolder, String entityName) {
        Map<String, Object> keys = keyHolder.getKeys();
        if (keys != null) {
            for (Map.Entry<String, Object> entry : keys.entrySet()) {
                if ("id".equalsIgnoreCase(entry.getKey()) && entry.getValue() instanceof Number number) {
                    return number.longValue();
                }
            }
            if (keys.size() == 1) {
                Object only = keys.values().iterator().next();
                if (only instanceof Number number) {
                    return number.longValue();
                }
            }
        }
        throw new IllegalStateException("无法获取 " + entityName + " 的生成主键");
    }
}
