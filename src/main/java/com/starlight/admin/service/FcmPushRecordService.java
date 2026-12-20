package com.starlight.admin.service;

import com.starlight.admin.dto.FcmPushRecordDTO;
import com.starlight.admin.entity.FcmPushRecord;
import com.starlight.admin.mapper.FcmPushRecordMapper;
import com.starlight.admin.vo.FcmPushRecordVO;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class FcmPushRecordService {
    @Resource
    private FcmPushRecordMapper fcmPushRecordMapper;

    public void insertRecord(FcmPushRecord record){
        fcmPushRecordMapper.insert(record);
    }

    public List<FcmPushRecordVO> pageList(FcmPushRecordDTO dto) {
        int offset = (dto.getPageNum() - 1) * dto.getPageSize();
        List<FcmPushRecord> list = fcmPushRecordMapper.selectPage(dto, offset, dto.getPageSize());
        return list.stream().map(this::convertVO).collect(Collectors.toList());
    }

    public int pageCount(FcmPushRecordDTO dto) {
        return fcmPushRecordMapper.countPage(dto);
    }

    private FcmPushRecordVO convertVO(FcmPushRecord record) {
        FcmPushRecordVO vo = new FcmPushRecordVO();
        vo.setId(record.getId());
        vo.setConfigId(record.getConfigId());
        vo.setPackageName(record.getPackageName());
        vo.setCountryCode(record.getCountryCode());
        vo.setTopic(record.getTopic());
        vo.setPushTimePoint(record.getPushTimePoint());
        vo.setPushPayload(record.getPushPayload());
        vo.setFcmMessageId(record.getFcmMessageId());
        vo.setPushResult(record.getPushResult());
        vo.setErrorMsg(record.getErrorMsg());
        vo.setRetryCount(record.getRetryCount());
        vo.setExecuteTime(record.getExecuteTime());
        vo.setCreateTime(record.getCreateTime());
        return vo;
    }
}
