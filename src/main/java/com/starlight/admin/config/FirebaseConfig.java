package com.starlight.admin.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.ResourceUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/**
 * Firebase 初始化
 * serviceAccount 可以是 classpath: 路径，也可以是容器内绝对路径（生产通过环境变量注入）
 */
@Slf4j
@Configuration
public class FirebaseConfig {

    @Value("${firebase.service-account:/app/config/serviceAccountKey.json}")
    private String serviceAccountPath;

    @Bean
    public FirebaseApp firebaseApp() throws Exception {
        if (!FirebaseApp.getApps().isEmpty()) {
            return FirebaseApp.getInstance();
        }

        InputStream serviceAccount;
        if (serviceAccountPath.startsWith("classpath:")) {
            String path = serviceAccountPath.substring("classpath:".length());
            serviceAccount = getClass().getClassLoader().getResourceAsStream(path);
            if (serviceAccount == null) {
                log.warn("Firebase service account not found at classpath:{}, FCM push will not work until configured", path);
                return null;
            }
        } else {
            File file;
            try {
                file = ResourceUtils.getFile(serviceAccountPath);
            } catch (Exception e) {
                // 多项目改造后默认密钥可能不再挂在容器上，缺失不应阻断启动，
                // 其它项目仍可由运营后台上传后注册
                log.warn("Firebase serviceAccountKey.json not found at {}", serviceAccountPath);
                return null;
            }
            if (!file.exists()) {
                log.warn("Firebase serviceAccountKey.json not found at {}", serviceAccountPath);
                return null;
            }
            serviceAccount = new FileInputStream(file);
        }

        FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                .build();
        FirebaseApp app = FirebaseApp.initializeApp(options);
        log.info("Firebase initialized successfully");
        return app;
    }

    /**
     * FirebaseMessaging Bean，FirebaseApp 未初始化时返回 null，业务层调用前判空
     */
    @Bean
    public FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp) {
        if (firebaseApp == null) {
            log.warn("FirebaseApp is null, FirebaseMessaging bean will be null");
            return null;
        }
        return FirebaseMessaging.getInstance(firebaseApp);
    }
}
