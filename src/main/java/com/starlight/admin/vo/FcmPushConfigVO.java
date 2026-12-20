package com.starlight.admin.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class FcmPushConfigVO {
    private Long id;
    private String appName;
    private String packageName;
    private String title;
    private String description;
    private Integer status;
    private LocalDateTime createTime;

    //大图信息
    private String bigImageUrl;
    //小图信息
    private String smallImageUrl;

    private List<String> countryList;
    private List<String> timeList;
}
