package com.starlight.admin.controller;

import com.starlight.admin.dto.FcmPushConfigDTO;
import com.starlight.admin.dto.PageDTO;
import com.starlight.admin.entity.FcmPushConfig;
import com.starlight.admin.service.FcmPushConfigService;
import com.starlight.admin.vo.FcmPushConfigVO;
import com.starlight.admin.common.Result;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;

@RestController
@RequestMapping("/pushConfig")
public class FcmPushConfigController {
    @Resource
    private FcmPushConfigService fcmPushConfigService;

    @PostMapping("/add")
    public Result<Void> add(@Validated @RequestBody FcmPushConfigDTO dto, HttpServletRequest req){
        String operator = "admin"; // 从token拿登录用户名，按你项目改造
        fcmPushConfigService.save(dto, operator);
        return Result.success();
    }

    @PostMapping("/update")
    public Result<Void> update(@Validated @RequestBody FcmPushConfigDTO dto, HttpServletRequest req){
        String operator = "admin";
        fcmPushConfigService.update(dto, operator);
        return Result.success();
    }

    @PostMapping("/delete/{id}")
    public Result<Void> delete(@PathVariable Long id){
        fcmPushConfigService.delete(id);
        return Result.success();
    }

    @GetMapping("/detail/{id}")
    public Result<FcmPushConfigVO> detail(@PathVariable Long id){
        return Result.success(fcmPushConfigService.getDetail(id));
    }

    @GetMapping("/list")
    public Result<List<FcmPushConfigVO>> list(FcmPushConfig query, PageDTO pageDTO){
        List<FcmPushConfigVO> list = fcmPushConfigService.pageList(query, pageDTO);
        int total = fcmPushConfigService.pageCount(query);
        return Result.page(list,total);
    }
}
