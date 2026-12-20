package com.starlight.admin.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FcmPushRecord {
    private Long id;
    private Long configId;
    private String packageName;
    private String countryCode;
    private String topic;
    private String pushTimePoint; // HH:mm（UTC+0）
    private String pushPayload;
    private String fcmMessageId;
    private Integer pushResult; //0失败 1成功
    private String errorMsg;
    private Integer retryCount;
    private LocalDateTime executeTime; // UTC+0
    private LocalDateTime createTime;  // UTC+0
    private Integer isDeleted;
}
