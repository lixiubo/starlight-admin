package com.starlight.admin.task;

import cn.hutool.json.JSONUtil;
import com.starlight.admin.common.UtcTime;
import com.starlight.admin.entity.FcmPushConfig;
import com.starlight.admin.entity.FcmPushConfigCountry;
import com.starlight.admin.entity.FcmPushRecord;
import com.starlight.admin.fcm.FcmAppProjectResolver;
import com.starlight.admin.fcm.FcmSendResult;
import com.starlight.admin.config.FirebaseRegistry;
import com.starlight.admin.mapper.FcmPushConfigCountryMapper;
import com.starlight.admin.mapper.FcmPushConfigMapper;
import com.starlight.admin.mapper.OssImageMapper;
import com.starlight.admin.service.FcmPushRecordService;
import com.starlight.admin.fcm.FcmPushService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class FcmPushTask {
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    @Resource
    private FcmPushConfigMapper configMapper;
    @Resource
    private FcmPushConfigCountryMapper countryMapper;
    @Resource
    private OssImageMapper ossImageMapper;
    @Resource
    private FcmPushRecordService recordService;
    @Resource
    private FcmPushService fcmPushService;
    @Resource
    private FcmAppProjectResolver appProjectResolver;
    @Resource
    private FirebaseRegistry firebaseRegistry;

    private static final String TOPIC_AUTO_PUSH = "topic_auto_push";

    @Scheduled(cron = "0 0/15 * * * ?")
    public void pushTaskPeriodic() {
        String currentHhmm = UtcTime.now().format(HHMM);
        log.info("每15分钟定时推送任务启动，当前时间(UTC)：{}", currentHhmm);
        Map<String,String> dataMap = new HashMap<>();
        long timestamp = Instant.now().toEpochMilli();
        dataMap.put("timestamp",String.valueOf(timestamp));
        // 心跳 topic 与包无关，但包分散在多个 Firebase 项目里时必须每个项目各发一次，
        // 否则只落在 default 项目下的包能收到，新项目下的包收不到
        for (String appKey : firebaseRegistry.keys()) {
            try{
                FcmSendResult sendResult = fcmPushService.sendToTopic(appKey, TOPIC_AUTO_PUSH, null, null, dataMap);
                if(sendResult != null && sendResult.getMessageId() != null){
                    log.info("appKey:{} topic:{} 推送成功,msgId:{}",appKey,TOPIC_AUTO_PUSH,sendResult.getMessageId());
                }else {
                    log.error("appKey:{} topic:{} 推送失败",appKey,TOPIC_AUTO_PUSH);
                }
            }catch (Exception e){
                // 单个项目异常不影响其他项目
                log.error("appKey:{} topic:{} 推送异常",appKey,TOPIC_AUTO_PUSH,e);
            }
        }
        log.info("每15分钟定时推送任务结束");
    }

    @Scheduled(cron = "0 * * * * ?")
    public void pushTaskByConfig(){
        String currentHhmm = UtcTime.now().format(HHMM);
        log.info("FCM定时推送任务启动，当前时间(UTC)：{}", currentHhmm);
        List<FcmPushConfig> configList = configMapper.selectEffectiveConfigByTime(currentHhmm);
        if(configList.isEmpty()){
            log.info("没有匹配的生效推送配置");
            return;
        }
        for(FcmPushConfig cfg : configList){
            try{
                List<FcmPushConfigCountry> countryList = countryMapper.selectByConfigId(cfg.getId());
                // 包 -> Firebase 项目：一个项目下可以有多个包，一个包只属于一个项目
                String appKey = appProjectResolver.resolve(cfg.getPackageName());
                for(FcmPushConfigCountry country : countryList){
                    String topic = "topic_" + cfg.getPackageName() + "_" + country.getCountryCode();
                    //读取图片元信息
                    Map<String,String> dataMap = new HashMap<>();
                    dataMap.put("big", cfg.getBigImageUrl());
                    dataMap.put("little", cfg.getSmallImageUrl());

                    String payloadJson = JSONUtil.toJsonStr(dataMap);
                    FcmPushRecord record = new FcmPushRecord();
                    record.setConfigId(cfg.getId());
                    record.setPackageName(cfg.getPackageName());
                    record.setCountryCode(country.getCountryCode());
                    record.setTopic(topic);
                    record.setPushTimePoint(currentHhmm);
                    record.setPushPayload(payloadJson);
                    record.setExecuteTime(UtcTime.now());
                    record.setRetryCount(0);
                    try{
                        // 按包归属的项目发送；不同项目内同名 topic 互不影响
                        FcmSendResult sendResult = fcmPushService.sendToTopic(appKey, topic, cfg.getTitle(), cfg.getDescription(), dataMap);
                        if(sendResult != null && sendResult.getMessageId() != null){
                            record.setPushResult(1);
                            record.setFcmMessageId(sendResult.getMessageId());
                            record.setErrorMsg("");
                            log.info("appKey:{} topic:{} 推送成功,msgId:{}",appKey,topic,sendResult.getMessageId());
                        }else {
                            record.setPushResult(0);
                            log.error("appKey:{} topic:{} 推送失败",appKey,topic);
                        }

                    }catch (Exception e){
                        record.setPushResult(0);
                        record.setErrorMsg(e.getMessage());
                        log.error("topic:{} 推送异常",topic,e);
                    }
                    recordService.insertRecord(record);
                }
            }catch (Exception e){
                log.error("配置id:{} 推送处理异常",cfg.getId(),e);
            }
        }
    }
}
