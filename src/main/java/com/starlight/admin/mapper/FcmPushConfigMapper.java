package com.starlight.admin.mapper;

import com.starlight.admin.entity.FcmPushConfig;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface FcmPushConfigMapper {
    int insert(FcmPushConfig config);
    int updateById(FcmPushConfig config);
    int deleteById(@Param("id") Long id);
    FcmPushConfig selectById(@Param("id") Long id);
    List<FcmPushConfig> selectPage(@Param("config") FcmPushConfig config, @Param("offset") int offset, @Param("pageSize") int pageSize);
    int countPage(@Param("config") FcmPushConfig config);
    List<FcmPushConfig> selectEffectiveConfigByTime(@Param("hhmm") String hhmm);
}
