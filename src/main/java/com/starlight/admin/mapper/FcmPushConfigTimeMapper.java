package com.starlight.admin.mapper;

import com.starlight.admin.entity.FcmPushConfigTime;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface FcmPushConfigTimeMapper {
    int batchInsert(@Param("list") List<FcmPushConfigTime> list);
    int deleteByConfigId(@Param("configId") Long configId);
    int logicDeleteByConfigId(@Param("configId") Long configId);
    List<FcmPushConfigTime> selectByConfigId(@Param("configId") Long configId);
}
