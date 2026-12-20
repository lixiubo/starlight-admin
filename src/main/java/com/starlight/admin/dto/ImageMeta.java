package com.starlight.admin.dto;

import lombok.Data;

@Data
public class ImageMeta {
    private Integer width;
    private Integer height;
    private Long fileSize;
    private String mimeType;
}
