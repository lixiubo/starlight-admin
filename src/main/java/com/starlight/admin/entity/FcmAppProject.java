package com.starlight.admin.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 包（一个客户端 app）与 Firebase 项目的归属关系。
 * 一个项目下最多 30 个包；一个包只能属于一个项目。
 */
@Data
public class FcmAppProject {
    private Long id;

    /** 客户端包名，例如 com.xxx.game.b */
    private String packageName;

    /** 所属 Firebase 项目标识，对应 FcmProject.appKey */
    private String fcmProject;

    /** 1启用 0停用 */
    private Integer status;

    private String createBy;
    private String updateBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
