package com.starlight.admin.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Firebase 服务账号密钥的加解密（AES/GCM/NoPadding）。
 *
 * 密钥本体不落库、不落盘：加密后存 OSS，表里只留对象名和 IV。
 * 主密钥来自环境变量 FCM_SECRET_MASTER_KEY（Base64 编码的 32 字节），
 * 与数据库、OSS 分离，任何一方泄露都解不开。
 *
 * 未配置主密钥时 isEnabled() 返回 false，上传接口直接拒绝，
 * 但已注册的项目照常推送（推送链路不依赖本类）。
 */
@Slf4j
@Component
public class SecretCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec keySpec;

    public SecretCipher(@Value("${fcm.secret.master-key:}") String masterKeyBase64) {
        if (masterKeyBase64 == null || masterKeyBase64.trim().isEmpty()) {
            this.keySpec = null;
            log.warn("未配置 fcm.secret.master-key（环境变量 FCM_SECRET_MASTER_KEY），"
                    + "运营后台上传 Firebase 密钥的功能将不可用");
            return;
        }
        byte[] raw = Base64.getDecoder().decode(masterKeyBase64.trim());
        if (raw.length != 16 && raw.length != 24 && raw.length != 32) {
            throw new IllegalStateException("主密钥长度非法，应为 16/24/32 字节的 Base64 串");
        }
        this.keySpec = new SecretKeySpec(raw, "AES");
        log.info("密钥加密器初始化完成，密钥长度 {} 字节", raw.length);
    }

    /** 主密钥未配置时不可加密，上传接口据此拒绝 */
    public boolean isEnabled() {
        return keySpec != null;
    }

    /** 生成随机 IV（Base64），与密文分开放，泄露密文不算泄露 */
    public String randomIv() {
        byte[] iv = new byte[IV_LENGTH];
        random.nextBytes(iv);
        return Base64.getEncoder().encodeToString(iv);
    }

    public byte[] encrypt(byte[] plain, String ivBase64) {
        requireEnabled();
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, decode(ivBase64)));
            return cipher.doFinal(plain);
        } catch (Exception e) {
            throw new BizException(500, "密钥加密失败: " + e.getMessage());
        }
    }

    public byte[] decrypt(byte[] cipherText, String ivBase64) {
        requireEnabled();
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, decode(ivBase64)));
            return cipher.doFinal(cipherText);
        } catch (Exception e) {
            // 主密钥换过或密文损坏都会走到这里，属于不可自愈错误，必须人工介入
            throw new BizException(500, "密钥解密失败，主密钥可能已变更: " + e.getMessage());
        }
    }

    private void requireEnabled() {
        if (keySpec == null) {
            throw new BizException(500, "未配置 fcm.secret.master-key，无法加解密密钥文件");
        }
    }

    private byte[] decode(String ivBase64) {
        return Base64.getDecoder().decode(ivBase64.getBytes(StandardCharsets.UTF_8));
    }
}
