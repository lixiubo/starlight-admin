package com.starlight.admin.service;

import com.starlight.admin.entity.OssImage;
import com.starlight.admin.vo.OssImageVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface OssImageService {

    public OssImageVO upload(MultipartFile file);

    public List<OssImage> list();

    public void delete(Long id);
}
