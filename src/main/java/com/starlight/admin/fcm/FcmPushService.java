package com.starlight.admin.fcm;

import com.aliyuncs.utils.StringUtils;
import com.google.firebase.messaging.*;
import com.starlight.admin.common.BizException;
import com.starlight.admin.config.FirebaseRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * FCM 推送服务（多项目版）
 * - Topic 群发：所有订阅该主题的设备
 * - Multicast：指定一批 token（每次最多 500）
 *
 * 每个 Firebase 项目一个实例，通过 appKey 路由。不传 appKey 时走 default，
 * 保证存量调用方与老包行为不变。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FcmPushService {

    @Resource
    private FirebaseRegistry firebaseRegistry;

    /**
     * Topic 群发（默认项目，兼容存量调用）
     */
    public FcmSendResult sendToTopic(String topic, String title, String body,
                                     Map<String, String> data) throws Exception {
        return sendToTopic(FirebaseRegistry.DEFAULT_APP_KEY, topic, title, body, data);
    }

    /**
     * Topic 群发（指定 Firebase 项目）
     *
     * @param appKey 项目标识，对应 fcm_project.app_key；不同项目内同名 topic 互不影响
     */
    public FcmSendResult sendToTopic(String appKey, String topic, String title, String body,
                                     Map<String, String> data) throws Exception {
        Message.Builder builder = Message.builder().setTopic(topic);
        if (!StringUtils.isEmpty(title)) {
            builder.putData("title", title);
        }
        if (!StringUtils.isEmpty(body)) {
            builder.putData("body", body);
        }
        if (data != null && !data.isEmpty()) {
            builder.putAllData(data);
        }

        Message message = builder.build();
        FcmSendResult result = new FcmSendResult();
        result.setMessageId(sendToTopic(appKey, topic, message));
        return result;
    }

    private String sendToTopic(String appKey, String topic, Message message) {
        FirebaseMessaging messaging = requireMessaging(appKey);
        int maxRetry = 3;
        int sleepMs = 1000;
        String messageId = null;
        for (int i = 0; i < maxRetry; i++) {
            try {
                log.info("FCM推送开始, appKey={}, topic={}, times={}", appKey, topic, maxRetry);
                messageId = messaging.send(message);
                break;
            } catch (FirebaseMessagingException e) {
                MessagingErrorCode code = e.getMessagingErrorCode();
                boolean canRetry = code == MessagingErrorCode.UNAVAILABLE
                        || code == MessagingErrorCode.INTERNAL
                        || code == MessagingErrorCode.QUOTA_EXCEEDED;
                if (!canRetry || i == maxRetry - 1) {
                    log.error("FCM推送失败, appKey={}, topic={}, errorCode={}", appKey, topic, code, e);
                    break;
                }
                log.warn("FCM推送失败，准备重试, appKey={}, topic={}, errorCode={}, sleep {}ms",
                        appKey, topic, code, sleepMs);
                try {
                    Thread.sleep(sleepMs);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(ex);
                }
                sleepMs *= 2;
            }
        }
        if (messageId != null) {
            log.info("FCM推送成功, appKey={}, topic={}, messageId={}", appKey, topic, messageId);
        } else {
            log.info("FCM推送失败, appKey={}, topic={}, times={}", appKey, topic, maxRetry);
        }
        return messageId;
    }

    /**
     * Multicast 批量推送（默认项目，兼容存量调用）
     */
    public FcmSendResult sendToTokens(List<String> tokens, String title, String body,
                                      Map<String, String> data) throws Exception {
        return sendToTokens(FirebaseRegistry.DEFAULT_APP_KEY, tokens, title, body, data);
    }

    /**
     * Multicast 批量推送（一次最多 500 个 token）
     *
     * 注意：token 与 Firebase 项目绑定，跨项目发送会返回 SENDER_ID_MISMATCH，
     * 调用方必须保证 tokens 都属于 appKey 对应的项目。
     */
    public FcmSendResult sendToTokens(String appKey, List<String> tokens, String title, String body,
                                      Map<String, String> data) throws Exception {
        if (tokens == null || tokens.isEmpty()) {
            throw new IllegalArgumentException("tokens 不能为空");
        }
        if (tokens.size() > 500) {
            throw new IllegalArgumentException("multicast 一次最多 500 个 token，请分批调用");
        }
        FirebaseMessaging messaging = requireMessaging(appKey);

        MulticastMessage.Builder builder = MulticastMessage.builder()
                .addAllTokens(tokens)
                .setNotification(Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build());

        if (data != null && !data.isEmpty()) {
            builder.putAllData(data);
        }

        BatchResponse response = messaging.sendMulticast(builder.build());
        log.info("FCM multicast done, appKey={}, total={}, success={}, failure={}",
                appKey, tokens.size(), response.getSuccessCount(), response.getFailureCount());

        FcmSendResult result = new FcmSendResult();
        result.setSuccessCount(response.getSuccessCount());
        result.setFailureCount(response.getFailureCount());

        // 收集失败 token，方便业务清理无效 token
        Map<String, String> failed = new HashMap<>();
        List<SendResponse> responses = response.getResponses();
        for (int i = 0; i < responses.size(); i++) {
            SendResponse resp = responses.get(i);
            if (!resp.isSuccessful()) {
                String token = tokens.get(i);
                String errCode = resp.getException() != null
                        && resp.getException().getErrorCode() != null
                        ? resp.getException().getErrorCode().name()
                        : "UNKNOWN";
                failed.put(token, errCode);
                log.warn("FCM send failed, appKey={}, token={}, error={}", appKey, token, errCode);
            }
        }
        result.setFailedTokens(failed);
        return result;
    }

    /**
     * 取项目实例。未注册直接报错，避免静默把消息发到错误项目。
     */
    private FirebaseMessaging requireMessaging(String appKey) {
        String key = StringUtils.isEmpty(appKey) ? FirebaseRegistry.DEFAULT_APP_KEY : appKey;
        FirebaseMessaging messaging = firebaseRegistry.get(key);
        if (messaging == null) {
            throw new BizException(500, "Firebase 项目未注册: " + key + "，请检查密钥配置");
        }
        return messaging;
    }
}
