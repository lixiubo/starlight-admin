package com.starlight.admin.service.impl;

import com.aliyun.oss.OSS;
import com.starlight.admin.common.BizException;
import com.starlight.admin.common.UtcTime;
import com.starlight.admin.config.OssConfig;
import com.starlight.admin.dto.ImageMeta;
import com.starlight.admin.entity.OssImage;
import com.starlight.admin.mapper.OssImageMapper;
import com.starlight.admin.service.OssImageService;
import com.starlight.admin.vo.OssImageVO;
import com.starlight.admin.util.ImageMetaUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * 图片上传OSS + 入库
 * 上传时解析宽高、大小、MIME，按包名归类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OssImageServiceImpl implements OssImageService {

    private final OSS ossClient;
    private final OssConfig ossConfig;
    private final OssImageMapper ossImageMapper;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /**
     * 上传图片到OSS并入库
     *
     * @param file
     */
    public OssImageVO upload(MultipartFile file) {
        if (ossClient == null) {
            throw new BizException(500, "OSS未配置，请检查accessKeyId");
        }
        if (file.isEmpty()) {
            throw new BizException(400, "上传文件不能为空");
        }

        try {
            // 1. 解析图片元数据（宽高、大小、MIME）
            ImageMeta meta = ImageMetaUtil.parseMeta(file);

            // 2. 生成OSS objectName：starlight/2026/10/21/uuid.jpg（目录日期按 UTC 计算）
            String originalFilename = file.getOriginalFilename();
            String suffix = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String datePath = UtcTime.today().format(DATE_FMT);
            String objectName = ossConfig.getDirPrefix() + datePath + "/"
                    + UUID.randomUUID().toString().replace("-", "") + suffix;

            // 3. 上传OSS（用byte数组，复用流）
            byte[] bytes = ImageMetaUtil.toBytes(file.getInputStream());
            ossClient.putObject(ossConfig.getBucketName(), objectName, new ByteArrayInputStream(bytes));

            String domain = ossConfig.getPublicDomain();
            if (domain.endsWith("/")) {
                domain = domain.substring(0, domain.length() - 1);
            }
            String fullUrl = domain + "/" + objectName;

            // 4. 入库
            OssImage image = new OssImage();
            image.setImageName(originalFilename);
            image.setImageType(meta.getMimeType());
            image.setOssUrl(fullUrl);
            image.setOssKey(objectName);
            image.setFileSize(meta.getFileSize());
            image.setImageType(meta.getMimeType());
            image.setWidth(meta.getWidth());
            image.setHeight(meta.getHeight());
            image.setUploadBy("admin");
            ossImageMapper.insert(image);

            log.info("图片上传成功, id={}, size={}x{}, url={}",
                    image.getId(), meta.getWidth(), meta.getHeight(), fullUrl);

            // 5. 组装返回VO，带运营提示
            OssImageVO vo = new OssImageVO();
            vo.setId(image.getId());
            vo.setOssUrl(fullUrl);
            vo.setWidth(meta.getWidth());
            vo.setHeight(meta.getHeight());
            vo.setFileSize(meta.getFileSize());
            vo.setImageType(meta.getMimeType());
            return vo;

        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("图片上传OSS失败", e);
            throw new BizException(500, "图片上传失败: " + e.getMessage());
        }
    }

    /**
     * 按包名查询图片列表
     */
    public List<OssImage> list() {
        return ossImageMapper.selectList();
    }

    /**
     * 删除图片（OSS + 数据库）
     */
    public void delete(Long id) {
        OssImage image = ossImageMapper.selectById(id);
        if (image == null) {
            throw new BizException(404, "图片不存在");
        }
        // 删除OSS文件
        try {
            ossClient.deleteObject(ossConfig.getBucketName(), image.getOssKey());
        } catch (Exception e) {
            log.warn("删除OSS文件失败, key={}, err={}", image.getOssKey(), e.getMessage());
        }
        // 删除数据库记录
        ossImageMapper.logicDeleteById(id);
        log.info("图片删除成功, id={}, key={}", id, image.getOssKey());
    }
}
