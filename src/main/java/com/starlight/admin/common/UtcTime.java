package com.starlight.admin.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 全局时间口径：UTC+0。
 *
 * <p>业务代码不要直接使用 {@code LocalDateTime.now()} / {@code LocalDate.now()}
 * 这类依赖 JVM 默认时区的方法，统一从这里取时间，保证无论部署机器 / 容器时区如何，
 * 入库、定时推送、OSS 目录、日志都是 UTC 时间。</p>
 */
public final class UtcTime {

    /** UTC+0 时区。 */
    public static final ZoneOffset ZONE = ZoneOffset.UTC;

    private UtcTime() {
    }

    /** 当前 UTC 时间（不带时区信息，口径为 UTC）。 */
    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    /** 当前 UTC 日期。 */
    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
