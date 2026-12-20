package com.starlight.admin.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FcmPushConfigTime {
    private Long id;
    private Long configId;
    private String pushTime; // HH:mm（UTC+0）
    private LocalDateTime createTime;
    private Integer isDeleted;
}
