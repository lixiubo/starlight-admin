package com.starlight.admin.common.config;

import ch.qos.logback.classic.LoggerContext;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 启动 / 停止时打印关键信息，并在启动后自检日志目录是否可写。
 * ECS 上“日志没打印”时，先看这里输出的 logDir 和 writable。
 */
@Slf4j
@Component
public class StartupLogger implements EnvironmentAware {

    private Environment environment;

    @Value("${server.port:8080}")
    private int serverPort;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        String profiles = environment == null ? "" : String.join(",", environment.getActiveProfiles());
        if (profiles.isEmpty()) {
            profiles = "default";
        }

        Path logDir = Paths.get(resolveLogPath()).toAbsolutePath().normalize();
        boolean writable = Files.isDirectory(logDir) && Files.isWritable(logDir);

        log.info("================================================================");
        log.info("starlight-admin started successfully");
        log.info("profiles={}, port={}, contextPath={}",
                profiles, serverPort, contextPath.isEmpty() ? "/" : contextPath);
        log.info("java={}, os={}, pid={}",
                System.getProperty("java.version"),
                System.getProperty("os.name") + " " + System.getProperty("os.arch"),
                runtimePid());
        log.info("logDir={}, writable={}", logDir, writable);
        if (!writable) {
            log.warn("日志目录不存在或不可写，文件日志将无法落盘（控制台日志不受影响）。"
                    + "请检查环境变量 LOG_DIR 及 ECS 上挂载目录的权限: {}", logDir);
        }
        log.info("================================================================");
    }

    @PreDestroy
    public void onShutdown() {
        log.info("starlight-admin shutting down");
    }

    /**
     * 与 logback-spring.xml 中的 LOG_PATH 保持一致：
     * 优先 LOG_DIR 环境变量，其次 logback 解析后的 LOG_PATH，最后 ./logs。
     */
    private String resolveLogPath() {
        String env = System.getenv("LOG_DIR");
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext) {
            String path = ((LoggerContext) factory).getProperty("LOG_PATH");
            if (path != null && !path.trim().isEmpty()) {
                return path.trim();
            }
        }
        return "./logs";
    }

    private String runtimePid() {
        try {
            // 形如 12345@hostname
            return ManagementFactory.getRuntimeMXBean().getName();
        } catch (Exception e) {
            return "unknown";
        }
    }
}
