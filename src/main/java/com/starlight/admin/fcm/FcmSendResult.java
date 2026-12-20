package com.starlight.admin.fcm;

import lombok.Data;

import java.util.Map;

@Data
public class FcmSendResult {
    /** 成功条数 */
    private int successCount;
    /** 失败条数 */
    private int failureCount;
    /** 失败的 token 及原因 */
    private Map<String, String> failedTokens;
    /** FCM 返回的 messageId（topic 推送时） */
    private String messageId;
}
