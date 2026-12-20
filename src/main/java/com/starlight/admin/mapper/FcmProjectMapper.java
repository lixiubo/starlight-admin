package com.starlight.admin.mapper;

import com.starlight.admin.entity.FcmProject;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface FcmProjectMapper {

    int insert(FcmProject project);

    /** 上传新密钥或轮换密钥时更新 */
    int updateSecret(FcmProject project);

    int updateStatus(@Param("appKey") String appKey, @Param("status") Integer status,
                     @Param("operator") String operator);

    FcmProject selectByAppKey(@Param("appKey") String appKey);

    /** 启动时加载：所有启用的项目 */
    List<FcmProject> selectEnabled();
}
