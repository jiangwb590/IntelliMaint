package com.llmops.common.utils;

import java.util.UUID;

/**
 * ID生成工具类
 */
public class IdUtils {

    private static final SnowflakeIdGenerator snowflakeIdGenerator = new SnowflakeIdGenerator(1, 1);

    /**
     * 生成UUID (不带横线)
     */
    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 生成雪花ID
     */
    public static long snowflakeId() {
        return snowflakeIdGenerator.nextId();
    }

    /**
     * 生成雪花ID字符串
     */
    public static String snowflakeIdStr() {
        return snowflakeIdGenerator.nextIdStr();
    }

    /**
     * 生成API Key
     */
    public static String apiKey() {
        return "sk-" + uuid().substring(0, 24);
    }
}
