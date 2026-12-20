package com.starlight.admin.controller;

import com.starlight.admin.dto.FcmPushRecordDTO;
import com.starlight.admin.service.FcmPushRecordService;
import com.starlight.admin.vo.FcmPushRecordVO;
import com.starlight.admin.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import javax.annotation.Resource;
import java.util.List;

@RestController
@RequestMapping("/pushRecord")
public class FcmPushRecordController {

    @Resource
    private FcmPushRecordService fcmPushRecordService;

    @GetMapping("/page")
    public Result<List<FcmPushRecordVO>> page(FcmPushRecordDTO dto){
        List<FcmPushRecordVO> list = fcmPushRecordService.pageList(dto);
        int total = fcmPushRecordService.pageCount(dto);
        return Result.page(list, total);
    }
}
