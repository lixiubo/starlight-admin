package com.starlight.admin.fcm;

import com.starlight.admin.entity.FcmAppProject;
import com.starlight.admin.mapper.FcmAppProjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 包名 -> Firebase 项目（appKey）解析。
 *
 * 定时任务每分钟跑一次，如果每次都查库会持续压库，因此本地缓存 5 分钟。
 * 运营在后台改动包归属后，最多 5 分钟生效，无需重启。
 */
@Slf4j
@Component
public class FcmAppProjectResolver {

    /** 缓存有效期，运营改动最多等这么久生效 */
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    @Resource
    private FcmAppProjectMapper fcmAppProjectMapper;

    private volatile Map<String, String> cache = new ConcurrentHashMap<>();
    private volatile long expireAt = 0L;

    /** 已经告警过的包名，避免每分钟刷同一条 WARN */
    private final Set<String> warnedPackages = ConcurrentHashMap.newKeySet();

    /**
     * 解析包名对应的项目。
     * 未登记时回落到 default：推送是运营动作，宁可发到老项目也不要中断整条配置。
     */
    public String resolve(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return "default";
        }
        String pkg = packageName.trim();
        refreshIfExpired();

        String appKey = cache.get(pkg);
        if (appKey != null) {
            return appKey;
        }
        // 缓存未命中再查一次库：刚登记的包不必等 5 分钟，也覆盖过期后的首次访问
        FcmAppProject row = fcmAppProjectMapper.selectByPackage(pkg);
        if (row != null && row.getStatus() != null && row.getStatus() == 1) {
            cache.put(pkg, row.getFcmProject());
            return row.getFcmProject();
        }
        if (warnedPackages.add(pkg)) {
            log.warn("包未登记 Firebase 项目，回落 default, package={}（请在后台登记包归属）", pkg);
        }
        return "default";
    }

    /** 运营改动归属后主动失效缓存 */
    public void evictAll() {
        expireAt = 0L;
        cache = new ConcurrentHashMap<>();
        warnedPackages.clear();
        log.info("Firebase 包归属缓存已清空，下次推送重新加载");
    }

    private void refreshIfExpired() {
        long now = System.currentTimeMillis();
        if (now < expireAt) {
            return;
        }
        synchronized (this) {
            if (now < expireAt) {
                return;
            }
            try {
                List<FcmAppProject> rows = fcmAppProjectMapper.selectEnabled();
                Map<String, String> fresh = new ConcurrentHashMap<>();
                for (FcmAppProject row : rows) {
                    fresh.put(row.getPackageName(), row.getFcmProject());
                }
                cache = fresh;
                expireAt = now + CACHE_TTL_MS;
                warnedPackages.clear();
                log.info("Firebase 包归属缓存刷新完成，已登记包数={}", fresh.size());
            } catch (Exception e) {
                // 刷失败沿用旧缓存，避免一次抖动让所有包回落 default
                log.error("刷新包归属缓存失败，继续使用旧缓存", e);
                expireAt = now + 30 * 1000L;
            }
        }
    }
}
