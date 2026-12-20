package com.starlight.admin.oss;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.PutObjectResult;
import com.starlight.admin.common.BizException;
import com.starlight.admin.common.UtcTime;
import com.starlight.admin.config.OssConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 阿里云 OSS 文件上传
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OssService {

    private final OSS ossClient;
    private final OssConfig ossConfig;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /**
     * 上传文件，返回可访问 URL
     */
    public String upload(MultipartFile file) {
        if (ossClient == null) {
            throw new BizException(500, "OSS 未配置，请检查 accessKeyId 等参数");
        }
        if (file.isEmpty()) {
            throw new BizException(400, "上传文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();
        String ext = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            ext = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        // 生成 objectName: starlight/2026/10/19/uuid.jpg（目录日期按 UTC 计算）
        String datePath = UtcTime.today().format(DATE_FMT);
        String objectName = ossConfig.getDirPrefix() + datePath + "/"
                + UUID.randomUUID().toString().replace("-", "") + ext;

        try {
            PutObjectResult result = ossClient.putObject(
                    ossConfig.getBucketName(), objectName, file.getInputStream());
            log.info("OSS upload success, object={}, etag={}, size={}",
                    objectName, result.getETag(), file.getSize());

            // 拼接访问 URL（注意 bucket 要开公共读，或用 CDN 签名 URL）
            String domain = ossConfig.getPublicDomain();
            if (domain.endsWith("/")) {
                domain = domain.substring(0, domain.length() - 1);
            }
            return domain + "/" + objectName;
        } catch (IOException e) {
            log.error("OSS upload failed", e);
            throw new BizException(500, "文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 按指定对象名写入字节流，用于 Firebase 密钥密文这类不允许生成可访问 URL 的文件。
     * 不拼接 public-domain，objectName 由调用方给全（含目录前缀）。
     */
    public void putObject(String objectName, byte[] content) {
        if (ossClient == null) {
            throw new BizException(500, "OSS 未配置，请检查 accessKeyId 等参数");
        }
        try {
            ossClient.putObject(ossConfig.getBucketName(), objectName, new ByteArrayInputStream(content));
            log.info("OSS putObject success, object={}, size={}", objectName, content.length);
        } catch (Exception e) {
            log.error("OSS putObject failed, object={}", objectName, e);
            throw new BizException(500, "文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 按对象名读取全部字节，服务启动时加载 Firebase 密钥密文用。
     */
    public byte[] getObject(String objectName) {
        if (ossClient == null) {
            throw new BizException(500, "OSS 未配置，请检查 accessKeyId 等参数");
        }
        try (OSSObject obj = ossClient.getObject(ossConfig.getBucketName(), objectName);
             InputStream in = obj.getObjectContent()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            return out.toByteArray();
        } catch (Exception e) {
            log.error("OSS getObject failed, object={}", objectName, e);
            throw new BizException(500, "读取密钥文件失败: " + e.getMessage());
        }
    }
}
