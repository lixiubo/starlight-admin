package com.starlight.admin.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import com.starlight.admin.common.BizException;
import com.starlight.admin.common.SecretCipher;
import com.starlight.admin.config.FirebaseRegistry;
import com.starlight.admin.entity.FcmAppProject;
import com.starlight.admin.entity.FcmProject;
import com.starlight.admin.fcm.FcmAppProjectResolver;
import com.starlight.admin.mapper.FcmAppProjectMapper;
import com.starlight.admin.mapper.FcmProjectMapper;
import com.starlight.admin.oss.OssService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Firebase 项目与包归属的运营后台服务。
 *
 * 运营在这里完成两件事：
 * 1. 新增项目：上传服务账号密钥（加密后存 OSS）并即时注册，无需重启、无需开发介入
 * 2. 登记包归属：某个包名发往哪个项目，定时推送按此路由
 */
@Slf4j
@Service
public class FcmProjectService {

    /** Firebase 单个项目最多 30 个 app，留 3 个余量给 iOS/Web/测试包 */
    private static final int MAX_APPS_PER_PROJECT = 27;

    @Resource
    private FcmProjectMapper fcmProjectMapper;
    @Resource
    private FcmAppProjectMapper fcmAppProjectMapper;
    @Resource
    private OssService ossService;
    @Resource
    private SecretCipher secretCipher;
    @Resource
    private FirebaseRegistry firebaseRegistry;
    @Resource
    private FcmAppProjectResolver appProjectResolver;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 新增项目：上传密钥 + 注册。已存在的 appKey 视为轮换密钥。
     */
    @Transactional(rollbackFor = Exception.class)
    public FcmProject addProject(String appKey, MultipartFile file, String operator) {
        validateAppKey(appKey);
        if (file == null || file.isEmpty()) {
            throw new BizException(400, "密钥文件不能为空");
        }
        if (!secretCipher.isEnabled()) {
            throw new BizException(500, "未配置 fcm.secret.master-key，无法保存密钥");
        }

        byte[] plain;
        try {
            plain = file.getBytes();
        } catch (IOException e) {
            throw new BizException(400, "读取上传文件失败: " + e.getMessage());
        }

        // 1. 结构校验：必须是服务账号密钥，含私钥
        String projectId = parseProjectId(plain);

        // 2. 有效性校验：能换出 access token 才说明私钥可用，避免把错文件存进去
        validateCredential(plain);

        // 3. 加密后存 OSS，对象名带时间戳，轮换不会覆盖旧密文（便于回滚）
        String iv = secretCipher.randomIv();
        byte[] cipherText = secretCipher.encrypt(plain, iv);
        String ossKey = "fcm/keys/" + appKey + "-" + System.currentTimeMillis() + ".enc";
        ossService.putObject(ossKey, cipherText);

        // 4. 落库：新增或更新密钥
        FcmProject existing = fcmProjectMapper.selectByAppKey(appKey);
        FcmProject project = new FcmProject();
        project.setAppKey(appKey);
        project.setProjectId(projectId);
        project.setSecretOssKey(ossKey);
        project.setSecretIv(iv);
        project.setStatus(1);
        project.setCreateBy(operator);
        project.setUpdateBy(operator);
        if (existing == null) {
            fcmProjectMapper.insert(project);
        } else {
            fcmProjectMapper.updateSecret(project);
        }

        // 5. 立即注册，推送马上可用（双缓冲切换，不打断在途发送）
        registerSafely(appKey, plain);

        log.info("Firebase 项目保存成功, appKey={}, projectId={}, operator={}, 轮换={}",
                appKey, projectId, operator, existing != null);
        return project;
    }

    /** 停用/启用。停用只摘掉内存实例，保留历史配置与密钥，便于随时恢复 */
    public void updateStatus(String appKey, Integer status, String operator) {
        FcmProject project = fcmProjectMapper.selectByAppKey(appKey);
        if (project == null) {
            throw new BizException(404, "项目不存在: " + appKey);
        }
        fcmProjectMapper.updateStatus(appKey, status, operator);
        if (status != null && status == 0) {
            firebaseRegistry.unregister(appKey);
            log.warn("Firebase 项目已停用并摘除实例, appKey={}, operator={}", appKey, operator);
        } else {
            // 重新启用时从 OSS 拉回密钥注册，失败则提示运营重新上传
            try {
                byte[] plain = secretCipher.decrypt(ossService.getObject(project.getSecretOssKey()), project.getSecretIv());
                registerSafely(appKey, plain);
            } catch (Exception e) {
                throw new BizException(500, "启用失败，密钥无法加载，请重新上传密钥文件: " + e.getMessage());
            }
        }
        appProjectResolver.evictAll();
    }

    public List<FcmProject> listProjects() {
        // 不返回密文字段，只暴露展示信息；密钥引用无法反推明文
        return fcmProjectMapper.selectEnabled();
    }

    /** 当前内存中已注册的项目，运营用它确认"上传后是否真的生效" */
    public Map<String, Object> loadedStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("loaded", firebaseRegistry.keys());
        status.put("count", firebaseRegistry.size());
        return status;
    }

    // ------------------------------------------------------------------
    // 包归属
    // ------------------------------------------------------------------

    public void saveAppProject(String packageName, String fcmProject, String operator) {
        if (packageName == null || packageName.trim().isEmpty()) {
            throw new BizException(400, "包名不能为空");
        }
        if (fcmProject == null || fcmProject.trim().isEmpty()) {
            throw new BizException(400, "Firebase 项目不能为空");
        }
        if (!"default".equals(fcmProject) && !firebaseRegistry.contains(fcmProject)) {
            throw new BizException(400, "Firebase 项目未注册: " + fcmProject + "，请先上传密钥");
        }
        String pkg = packageName.trim();
        FcmAppProject existing = fcmAppProjectMapper.selectByPackage(pkg);
        if (existing != null && !existing.getFcmProject().equals(fcmProject)) {
            // 换项目等于客户端必须换 google-services.json 重新发版，提示运营确认
            log.warn("包切换 Firebase 项目, package={}, {} -> {}", pkg, existing.getFcmProject(), fcmProject);
        }
        int used = fcmAppProjectMapper.countByProject(fcmProject);
        if ((existing == null || !existing.getFcmProject().equals(fcmProject)) && used >= MAX_APPS_PER_PROJECT) {
            throw new BizException(400, "项目 " + fcmProject + " 已登记 " + used + " 个包，接近 30 个上限，请新建项目");
        }

        FcmAppProject row = new FcmAppProject();
        row.setId(existing == null ? null : existing.getId());
        row.setPackageName(pkg);
        row.setFcmProject(fcmProject);
        row.setStatus(1);
        row.setCreateBy(operator);
        row.setUpdateBy(operator);
        if (existing == null) {
            fcmAppProjectMapper.insert(row);
        } else {
            fcmAppProjectMapper.updateById(row);
        }
        appProjectResolver.evictAll();
    }

    public List<FcmAppProject> listApps() {
        return fcmAppProjectMapper.selectAll();
    }

    public void deleteApp(Long id) {
        fcmAppProjectMapper.deleteById(id);
        appProjectResolver.evictAll();
    }

    // ------------------------------------------------------------------
    // 内部
    // ------------------------------------------------------------------

    private void validateAppKey(String appKey) {
        if (appKey == null || appKey.trim().isEmpty()) {
            throw new BizException(400, "项目标识不能为空");
        }
        // 与 FirebaseApp name 一致，只允许字母数字下划线中划线，便于日志检索
        if (!appKey.matches("[A-Za-z0-9_-]{1,32}")) {
            throw new BizException(400, "项目标识只能是 1~32 位字母、数字、下划线或中划线");
        }
    }

    /** 解析 project_id，同时校验文件确实是服务账号密钥 */
    private String parseProjectId(byte[] plain) {
        JsonNode node;
        try {
            node = objectMapper.readTree(plain);
        } catch (IOException e) {
            throw new BizException(400, "文件不是合法的 JSON");
        }
        if (!"service_account".equals(node.path("type").asText())
                || !node.hasNonNull("private_key")
                || !node.hasNonNull("project_id")) {
            throw new BizException(400, "不是 Firebase 服务账号密钥文件（需要 type=service_account 且含 private_key）");
        }
        return node.path("project_id").asText();
    }

    /** 用密钥换一次 access token，换不到说明密钥无效或已被删除 */
    private void validateCredential(byte[] plain) {
        try (ByteArrayInputStream in = new ByteArrayInputStream(plain)) {
            GoogleCredentials.fromStream(in).refreshAccessToken();
        } catch (IOException e) {
            throw new BizException(400, "密钥无法获取访问令牌，请确认密钥未失效: " + e.getMessage());
        }
    }

    private void registerSafely(String appKey, byte[] plain) {
        try {
            firebaseRegistry.register(appKey, plain);
        } catch (Exception e) {
            // 注册失败要让运营看到，不能只落库不生效
            throw new BizException(500, "密钥已保存但注册失败: " + e.getMessage());
        }
    }
}
