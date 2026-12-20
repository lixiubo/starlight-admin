package com.starlight.admin.fcm;

import cn.hutool.json.JSONUtil;
import com.starlight.admin.common.BizException;
import com.starlight.admin.common.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FCM 推送测试接口
 *
 * POST /api/fcm/push
 * {
 *   "type": "topic",            // topic | multicast
 *   "topic": "news",            // type=topic 时填
 *   "tokens": ["xxx","yyy"],    // type=multicast 时填（最多500）
 *   "title": "标题",
 *   "body": "内容",
 *   "data": {"page":"home","id":"123"}
 * }
 */
@Slf4j
@RestController
@RequestMapping("/fcm")
@RequiredArgsConstructor
public class FcmController {

    private final FcmPushService fcmPushService;

    @PostMapping("/push")
    public Result<FcmSendResult> push(@RequestBody FcmPushRequest req) {
        try {
            log.info("FCM消息推送开始。req:{}", JSONUtil.toJsonStr(req));
            FcmSendResult result;
            if ("topic".equalsIgnoreCase(req.getType())) {
                if (req.getTopic() == null || req.getTopic().isEmpty()) {
                    throw new BizException(400, "topic 不能为空");
                }
                result = fcmPushService.sendToTopic(req.getAppKey(), req.getTopic(), req.getTitle(), req.getBody(), req.getData());
            } else if ("multicast".equalsIgnoreCase(req.getType())) {
                if (req.getTokens() == null || req.getTokens().isEmpty()) {
                    throw new BizException(400, "tokens 不能为空");
                }
                result = fcmPushService.sendToTokens(req.getAppKey(), req.getTokens(), req.getTitle(), req.getBody(), req.getData());
            } else {
                throw new BizException(400, "type 必须是 topic 或 multicast");
            }
            log.info("FCM消息推送结束。req:{},result:{}", JSONUtil.toJsonStr(req),JSONUtil.toJsonStr(result));
            return Result.success(result);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("FCM 推送接口异常", e);
            throw new BizException(500, "FCM 推送失败: " + e.getMessage());
        }
    }
}
