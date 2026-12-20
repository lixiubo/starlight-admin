package com.starlight.admin.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class OssImage {
    private Long id;
    private String imageName;
    private String imageType;
    private String ossKey;
    private String ossUrl;
    private Integer width;
    private Integer height;
    private Long fileSize;
    private String uploadBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer isDeleted;
}
