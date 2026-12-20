package com.starlight.admin.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

@Data
public class FcmPushConfigDTO {
    private Long id;

    @NotBlank(message = "应用名称不能为空")
    private String appName;

    @NotBlank(message = "包名不能为空")
    private String packageName;

    @NotBlank(message = "标题不能为空")
    private String title;

    @NotBlank(message = "描述不能为空")
    private String description;

    @NotNull(message = "大图不能为空")
    private String bigImageUrl;

    @NotNull(message = "小图不能为空")
    private String smallImageUrl;

    private Integer status;

    @NotEmpty(message = "至少选择一个推送国家")
    private List<CountryItemDTO> countryList;

    @NotEmpty(message = "至少选择一个推送时间")
    private List<String> timeList;

    @Data
    public static class CountryItemDTO{
        @NotBlank(message = "国家编码不能为空")
        private String countryCode;
        @NotBlank(message = "国家名称不能为空")
        private String countryName;
    }
}
