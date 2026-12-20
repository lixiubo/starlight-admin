package com.starlight.admin.mapper;

import com.starlight.admin.entity.FcmAppProject;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface FcmAppProjectMapper {

    int insert(FcmAppProject row);

    int updateById(FcmAppProject row);

    int deleteById(@Param("id") Long id);

    FcmAppProject selectByPackage(@Param("packageName") String packageName);

    FcmAppProject selectById(@Param("id") Long id);

    List<FcmAppProject> selectAll();

    List<FcmAppProject> selectEnabled();

    /** 统计某个项目下已登记的包数，用于接近 30 个上限时提示 */
    int countByProject(@Param("fcmProject") String fcmProject);
}
