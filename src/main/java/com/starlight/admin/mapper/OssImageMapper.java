package com.starlight.admin.mapper;

import com.starlight.admin.entity.OssImage;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface OssImageMapper {

    int insert(OssImage ossImage);

    OssImage selectById(@Param("id") Long id);

    List<OssImage> selectList();

    int logicDeleteById(@Param("id") Long id);
}
