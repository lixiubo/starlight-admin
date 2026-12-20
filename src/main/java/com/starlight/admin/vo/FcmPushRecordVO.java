package com.starlight.admin.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FcmPushRecordVO {
    private Long id;
    private Long configId;
    private String packageName;
    private String countryCode;
    private String topic;
    private String pushTimePoint;
    private String pushPayload;
    private String fcmMessageId;
    private Integer pushResult;
    private String errorMsg;
    private Integer retryCount;
    private LocalDateTime executeTime;
    private LocalDateTime createTime;
}
