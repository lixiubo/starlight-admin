package com.starlight.admin.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Firebase 项目（一个项目最多 30 个 app，对应多把服务端密钥中的一把）。
 * 密钥本体不落库：加密后存 OSS，表里只留对象名与 IV。
 */
@Data
public class FcmProject {
    private Long id;

    /** 项目标识，与注册到 FirebaseRegistry 的 name 一致，例如 default / proj_02 */
    private String appKey;

    /** Firebase Project ID，从密钥文件解析，用于展示与排错 */
    private String projectId;

    /** 密钥密文在 OSS 上的对象名 */
    private String secretOssKey;

    /** AES-GCM 加密用的随机 IV（Base64） */
    private String secretIv;

    /** 1启用 0停用 */
    private Integer status;

    private String createBy;
    private String updateBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
