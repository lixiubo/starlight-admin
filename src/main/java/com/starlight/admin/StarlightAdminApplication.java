package com.starlight.admin;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.starlight.admin.mapper")
public class StarlightAdminApplication {

    public static void main(String[] args) {
        // 全局时间口径统一为 UTC+0：必须在日志、Spring、JDBC 等初始化之前设置，
        // 保证日志时间、cron 表达式、JDBC 时间转换、各类 SDK 都按 UTC 处理。
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        initLogDir();
        SpringApplication.run(StarlightAdminApplication.class, args);
    }

    /**
     * 在日志系统初始化前创建日志目录，避免目录不存在时文件日志静默失败。
     * 创建失败不影响启动：控制台日志始终可用。
     */
    private static void initLogDir() {
        String logDir = System.getenv("LOG_DIR");
        if (logDir == null || logDir.trim().isEmpty()) {
            logDir = "logs";
        }
        try {
            Path path = Paths.get(logDir).toAbsolutePath().normalize();
            Files.createDirectories(path);
            System.out.println("[bootstrap] log dir: " + path);
        } catch (Exception e) {
            System.err.println("[bootstrap] cannot create log dir " + logDir + ": " + e.getMessage());
        }
    }
}
