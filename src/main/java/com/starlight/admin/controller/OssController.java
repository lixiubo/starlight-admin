package com.starlight.admin.controller;

import com.starlight.admin.common.Result;
import com.starlight.admin.entity.OssImage;
import com.starlight.admin.oss.OssService;
import com.starlight.admin.service.OssImageService;
import com.starlight.admin.vo.OssImageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * OSS 上传接口
 *
 * POST /api/oss/upload   (form-data: file)
 */
@RestController
@RequestMapping("/oss")
@RequiredArgsConstructor
public class OssController {

    private final OssService ossService;

    private final OssImageService ossImageService;

    @PostMapping("/image/upload")
    public Result<OssImageVO> upload(
            @RequestParam("file") MultipartFile file) {
        return Result.success(ossImageService.upload(file));
    }

    @GetMapping("/image/list")
    public Result<List<OssImage>> list() {
        return Result.success(ossImageService.list());
    }

    @DeleteMapping("/image/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        ossImageService.delete(id);
        return Result.success();
    }
}
