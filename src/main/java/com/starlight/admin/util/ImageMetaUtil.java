package com.starlight.admin.util;

import com.starlight.admin.dto.ImageMeta;
import lombok.var;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class ImageMetaUtil {

    /**
     * 解析图片元信息：宽、高、大小、mime
     * @param file 上传文件
     * @return ImageMeta
     */
    public static ImageMeta parseMeta(MultipartFile file) throws IOException {
        ImageMeta meta = new ImageMeta();
        // 文件大小直接取
        meta.setFileSize(file.getSize());
        meta.setMimeType(file.getContentType());

        // 把文件全部读到byte数组，实现流复用
        byte[] fileBytes = toBytes(file.getInputStream());
        try (InputStream is = new ByteArrayInputStream(fileBytes)) {
            // thumbnailator 读取宽高
            var bi = Thumbnails.of(is)
                    .scale(1).asBufferedImage();
            meta.setWidth(bi.getWidth());
            meta.setHeight(bi.getHeight());
        }
        return meta;
    }

    public static byte[] toBytes(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int len;
        while ((len = is.read(buf)) != -1) {
            bos.write(buf, 0, len);
        }
        return bos.toByteArray();
    }
}
