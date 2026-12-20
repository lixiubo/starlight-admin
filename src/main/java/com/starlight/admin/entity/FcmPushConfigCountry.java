package com.starlight.admin.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FcmPushConfigCountry {
    private Long id;
    private Long configId;
    private String countryCode;
    private String countryName;
    private LocalDateTime createTime;
    private Integer isDeleted;
}
