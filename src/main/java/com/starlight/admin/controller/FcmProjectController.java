package com.starlight.admin.controller;

import com.starlight.admin.common.Result;
import com.starlight.admin.entity.FcmAppProject;
import com.starlight.admin.entity.FcmProject;
import com.starlight.admin.service.FcmProjectService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * Firebase 多项目运营后台接口。
 *
 * 运营的完整操作流程：
 * 1. POST /fcmProject/add          上传服务账号密钥，登记并立即注册项目
 * 2. GET  /fcmProject/loaded       确认项目已出现在内存注册表里
 * 3. POST /fcmApp/save             把包名登记到某个项目下
 * 4. 定时推送按包归属自动路由，无需重启
 *
 * 注意：本项目当前没有登录体系，operator 统一取 admin，
 * 接入统一登录后改成从 token 解析，用于审计"谁上传了密钥"。
 */
@Slf4j
@RestController
@RequestMapping("/fcmProject")
public class FcmProjectController {

    @Resource
    private FcmProjectService fcmProjectService;

    /**
     * 新增项目 / 轮换密钥
     * form-data: appKey=proj_02, file=服务账号密钥 json
     */
    @PostMapping("/add")
    public Result<Map<String, String>> add(@RequestParam("appKey") String appKey,
                                           @RequestParam("file") MultipartFile file,
                                           HttpServletRequest req) {
        String operator = "admin";
        FcmProject project = fcmProjectService.addProject(appKey, file, operator);
        // 只回显可公开字段，绝不返回密钥内容或路径
        java.util.Map<String, String> data = new java.util.HashMap<>();
        data.put("appKey", project.getAppKey());
        data.put("projectId", project.getProjectId());
        log.info("运营新增 Firebase 项目, appKey={}, operator={}", appKey, operator);
        return Result.success(data);
    }

    /** 停用 / 启用：status=1 启用，0 停用 */
    @PostMapping("/status")
    public Result<Void> status(@RequestParam("appKey") String appKey,
                               @RequestParam("status") Integer status) {
        fcmProjectService.updateStatus(appKey, status, "admin");
        return Result.success();
    }

    /** 已登记项目列表（不含密钥） */
    @GetMapping("/list")
    public Result<List<FcmProject>> list() {
        return Result.success(fcmProjectService.listProjects());
    }

    /** 内存中真正可用的项目，用于上传后自检 */
    @GetMapping("/loaded")
    public Result<Map<String, Object>> loaded() {
        return Result.success(fcmProjectService.loadedStatus());
    }

    // ------------------------------------------------------------------
    // 包归属
    // ------------------------------------------------------------------

    /** 登记/修改某个包发往哪个项目 */
    @PostMapping("/app/save")
    public Result<Void> saveApp(@RequestParam("packageName") String packageName,
                                @RequestParam("fcmProject") String fcmProject) {
        fcmProjectService.saveAppProject(packageName, fcmProject, "admin");
        return Result.success();
    }

    @GetMapping("/app/list")
    public Result<List<FcmAppProject>> listApps() {
        return Result.success(fcmProjectService.listApps());
    }

    @PostMapping("/app/delete/{id}")
    public Result<Void> deleteApp(@PathVariable Long id) {
        fcmProjectService.deleteApp(id);
        return Result.success();
    }
}
