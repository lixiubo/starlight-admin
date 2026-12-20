package com.starlight.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FcmPushRecordDTO extends PageDTO {
    private Long configId;
    private String packageName;
    private String countryCode;
    private String topic;
    private Integer pushResult;
    private LocalDateTime startTime; // UTC+0
    private LocalDateTime endTime;   // UTC+0
}
