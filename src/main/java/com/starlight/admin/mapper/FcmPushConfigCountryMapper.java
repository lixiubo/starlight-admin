package com.starlight.admin.mapper;

import com.starlight.admin.entity.FcmPushConfigCountry;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface FcmPushConfigCountryMapper {
    int batchInsert(@Param("list") List<FcmPushConfigCountry> list);
    int deleteByConfigId(@Param("configId") Long configId);
    int logicDeleteByConfigId(@Param("configId") Long configId);
    List<FcmPushConfigCountry> selectByConfigId(@Param("configId") Long configId);
}
