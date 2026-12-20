package com.starlight.admin.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.starlight.admin.common.SecretCipher;
import com.starlight.admin.entity.FcmProject;
import com.starlight.admin.mapper.FcmProjectMapper;
import com.starlight.admin.oss.OssService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Firebase 多项目注册表：appKey -> FirebaseMessaging。
 *
 * 设计要点：
 * 1. 一个 Firebase 项目对应一把服务端密钥、一个 FirebaseMessaging 实例；
 *    一个项目下可以有最多 30 个包（app），共用同一实例发送，无需按包拆分。
 * 2. 注册只发生在三处：服务启动、运营新增项目、运营轮换密钥。
 *    推送链路上只是一次 ConcurrentHashMap.get，不读库、不下载、不解密。
 * 3. 密钥加密后存 OSS，本类在注册时下载 -> 解密 -> initializeApp。
 * 4. 单个项目注册失败不影响其他项目，也不阻断服务启动（推送是运营动作，
 *    宁可少一个项目也不能让整个服务起不来）。
 * 5. 轮换采用双缓冲：用带版本号的 app name 建新实例，原子替换引用后再销毁旧实例，
 *    避免"先删后建"打断正在发送的请求。
 */
@Slf4j
@Component
public class FirebaseRegistry implements ApplicationRunner {

    /** 默认项目标识，与配置文件里的 firebase.service-account 对应 */
    public static final String DEFAULT_APP_KEY = "default";

    /**
     * 一个项目在内存中的载体。
     * FirebaseMessaging 不暴露 app name，销毁旧实例必须自己记住对应的 FirebaseApp，
     * 否则轮换时旧 app 会一直留在 FirebaseApp 注册表里泄漏（一个进程最多几十个实例）。
     */
    public static class Entry {
        private final FirebaseApp app;
        private final FirebaseMessaging messaging;

        Entry(FirebaseApp app, FirebaseMessaging messaging) {
            this.app = app;
            this.messaging = messaging;
        }

        public FirebaseMessaging getMessaging() {
            return messaging;
        }

        public String getAppName() {
            return app.getName();
        }

        /** 销毁实例，切换/停用后调用 */
        void destroy() {
            app.delete();
        }
    }

    private final Map<String, Entry> registry = new ConcurrentHashMap<>();

    @Resource
    private FcmProjectMapper fcmProjectMapper;
    @Resource
    private OssService ossService;
    @Resource
    private SecretCipher secretCipher;

    /** 配置文件初始化的默认项目，可能为空（未配置密钥时） */
    @Resource(name = "firebaseMessaging")
    private FirebaseMessaging defaultMessaging;

    @PostConstruct
    public void initDefault() {
        if (defaultMessaging != null) {
            // 默认项目的 app 由 FirebaseConfig 初始化，名字固定为 [DEFAULT]
            registry.put(DEFAULT_APP_KEY, new Entry(FirebaseApp.getInstance(), defaultMessaging));
            log.info("Firebase 默认项目已注册, appKey={}", DEFAULT_APP_KEY);
        } else {
            log.warn("Firebase 默认项目未初始化（密钥缺失），default 相关推送将不可用");
        }
    }

    /**
     * 服务启动后加载数据库里登记的其它项目。
     * 放 ApplicationRunner 而不是 PostConstruct：此时数据源、Mapper 一定就绪。
     */
    @Override
    public void run(ApplicationArguments args) {
        loadFromDatabase();
    }

    /**
     * 从 fcm_project 表加载所有启用项目（default 例外，它来自配置文件）。
     * 可供运营在新增密钥后手动触发，实现不重启生效。
     */
    public void loadFromDatabase() {
        List<FcmProject> projects;
        try {
            projects = fcmProjectMapper.selectEnabled();
        } catch (Exception e) {
            log.error("加载 Firebase 项目列表失败，本次仅使用默认项目", e);
            return;
        }
        if (projects == null || projects.isEmpty()) {
            log.info("fcm_project 表无启用项目，当前注册: {}", registry.keySet());
            return;
        }
        for (FcmProject project : projects) {
            if (DEFAULT_APP_KEY.equals(project.getAppKey())) {
                // default 的密钥仍由配置文件/镜像提供，表里只作为展示记录
                continue;
            }
            try {
                byte[] plain = ossService.getObject(project.getSecretOssKey());
                byte[] keyJson = secretCipher.decrypt(plain, project.getSecretIv());
                register(project.getAppKey(), keyJson);
            } catch (Exception e) {
                // 单个项目失败不阻断，运维能在日志和 /fcmProject/loaded 里看到缺失
                log.error("Firebase 项目加载失败, appKey={}, projectId={}", project.getAppKey(), project.getProjectId(), e);
            }
        }
        log.info("Firebase 项目注册完成，当前已启用: {}", registry.keySet());
    }

    /**
     * 注册或轮换一个项目。同名 appKey 重复调用会自动切换到新实例。
     *
     * @param appKey  项目标识
     * @param keyJson 服务账号密钥明文
     */
    public synchronized void register(String appKey, byte[] keyJson) {
        // app name 带时间戳：FirebaseApp 同名不能重复 initializeApp，
        // 带版本号既能新建实例，又能在切换后安全销毁旧的
        String appName = appKey + "#" + System.currentTimeMillis();
        try (InputStream in = new ByteArrayInputStream(keyJson)) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(in))
                    .build();
            FirebaseApp app = FirebaseApp.initializeApp(options, appName);
            FirebaseMessaging messaging = FirebaseMessaging.getInstance(app);

            Entry old = registry.put(appKey, new Entry(app, messaging));
            if (old != null) {
                // 切换完再销毁旧实例，在途请求仍持有旧引用，不会被中断
                try {
                    old.destroy();
                } catch (Exception e) {
                    log.warn("旧 Firebase 实例销毁失败（不影响推送）, appName={}", old.getAppName(), e);
                }
            }
            log.info("Firebase 项目注册成功, appKey={}, appName={}", appKey, appName);
        } catch (Exception e) {
            throw new IllegalStateException("Firebase 项目注册失败: " + e.getMessage(), e);
        }
    }

    /** 取实例，未注册返回 null，由调用方决定报错还是降级 */
    public FirebaseMessaging get(String appKey) {
        Entry entry = registry.get(appKey);
        return entry == null ? null : entry.getMessaging();
    }

    public boolean contains(String appKey) {
        return registry.containsKey(appKey);
    }

    /** 已注册的项目标识，定时心跳按此遍历 */
    public List<String> keys() {
        List<String> keys = new ArrayList<>(registry.keySet());
        Collections.sort(keys);
        return keys;
    }

    public int size() {
        return registry.size();
    }

    public void unregister(String appKey) {
        Entry removed = registry.remove(appKey);
        if (removed != null) {
            try {
                removed.destroy();
            } catch (Exception e) {
                log.warn("Firebase 实例销毁失败, appKey={}", appKey, e);
            }
        }
    }
}
