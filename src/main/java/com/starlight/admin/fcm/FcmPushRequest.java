package com.starlight.admin.fcm;

import lombok.Data;

import java.util.Map;

@Data
public class FcmPushRequest {
    /**
     * 推送方式：topic / multicast
     */
    private String type;

    /**
     * Firebase 项目标识，对应 fcm_project.app_key；
     * 不填走 default（存量调用方不受影响）
     */
    private String appKey;

    /** type=topic 时填，例如 "topic_com.xxx.game_SG" */
    private String topic;

    /** type=multicast 时填，设备 token 列表（一次最多 500） */
    private java.util.List<String> tokens;

    /** 通知标题 */
    private String title;

    /** 通知内容 */
    private String body;

    /** 自定义业务参数，客户端拿到后跳转 */
    private Map<String, String> data;
}
