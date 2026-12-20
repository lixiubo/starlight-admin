package com.starlight.admin.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FcmPushConfig {
    private Long id;
    private String appName;
    private String packageName;
    private String title;
    private String description;
    private String bigImageUrl;
    private String smallImageUrl;
    private Integer status; // 0未生效 1生效
    private String createBy;
    private String updateBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer isDeleted;
}
