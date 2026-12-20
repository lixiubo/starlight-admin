package com.starlight.admin.vo;

import lombok.Data;

@Data
public class OssImageVO {
    private Long id;
    private String packageName;
    private String imageType;
    private String ossUrl;
    private Integer width;
    private Integer height;
    private Long fileSize;
    private String uploadBy;
    private String createTime;
    // 运营提示
    private String suggestTip;
}
