package com.starlight.admin.controller;

import com.starlight.admin.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/ping")
    public Result<Map<String, Object>> ping() {
        Map<String, Object> map = new HashMap<>();
        map.put("status", "UP");
        map.put("app", "starlight-admin");
        return Result.success(map);
    }
}
