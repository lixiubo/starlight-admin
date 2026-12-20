package com.starlight.admin.mapper;

import com.starlight.admin.dto.FcmPushRecordDTO;
import com.starlight.admin.entity.FcmPushRecord;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface FcmPushRecordMapper {
    int insert(FcmPushRecord record);

    List<FcmPushRecord> selectPage(@Param("query") FcmPushRecordDTO query, @Param("offset") int offset, @Param("pageSize") int pageSize);
    int countPage(@Param("query") FcmPushRecordDTO query);

}
