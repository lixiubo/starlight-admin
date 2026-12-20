package com.starlight.admin.service;

import com.starlight.admin.dto.FcmPushConfigDTO;
import com.starlight.admin.dto.PageDTO;
import com.starlight.admin.entity.FcmPushConfig;
import com.starlight.admin.entity.FcmPushConfigCountry;
import com.starlight.admin.entity.FcmPushConfigTime;
import com.starlight.admin.mapper.FcmPushConfigCountryMapper;
import com.starlight.admin.mapper.FcmPushConfigMapper;
import com.starlight.admin.mapper.FcmPushConfigTimeMapper;
import com.starlight.admin.vo.FcmPushConfigVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class FcmPushConfigService {
    @Resource
    private FcmPushConfigMapper fcmPushConfigMapper;
    @Resource
    private FcmPushConfigCountryMapper countryMapper;
    @Resource
    private FcmPushConfigTimeMapper timeMapper;
    @Autowired
    private FcmPushConfigCountryMapper fcmPushConfigCountryMapper;

    @Transactional(rollbackFor = Exception.class)
    public void save(FcmPushConfigDTO dto, String operator) {
        FcmPushConfig config = new FcmPushConfig();
        config.setAppName(dto.getAppName());
        config.setPackageName(dto.getPackageName());
        config.setTitle(dto.getTitle());
        config.setDescription(dto.getDescription());
        config.setBigImageUrl(dto.getBigImageUrl());
        config.setSmallImageUrl(dto.getSmallImageUrl());
        config.setStatus(dto.getStatus());
        config.setCreateBy(operator);
        config.setUpdateBy(operator);
        fcmPushConfigMapper.insert(config);
        Long configId = config.getId();

        // 保存国家
        List<FcmPushConfigCountry> countryList = dto.getCountryList().stream().map(item->{
            FcmPushConfigCountry c = new FcmPushConfigCountry();
            c.setConfigId(configId);
            c.setCountryCode(item.getCountryCode());
            c.setCountryName(item.getCountryName());
            return c;
        }).collect(Collectors.toList());
        countryMapper.batchInsert(countryList);

        // 保存时间
        List<FcmPushConfigTime> timeList = dto.getTimeList().stream().map(t->{
            FcmPushConfigTime ti = new FcmPushConfigTime();
            ti.setConfigId(configId);
            ti.setPushTime(t);
            return ti;
        }).collect(Collectors.toList());
        timeMapper.batchInsert(timeList);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(FcmPushConfigDTO dto, String operator) {
        Long configId = dto.getId();
        FcmPushConfig config = fcmPushConfigMapper.selectById(configId);
        if(config == null){
            throw new RuntimeException("配置不存在");
        }
        config.setAppName(dto.getAppName());
        config.setPackageName(dto.getPackageName());
        config.setTitle(dto.getTitle());
        config.setDescription(dto.getDescription());
        config.setBigImageUrl(dto.getBigImageUrl());
        config.setSmallImageUrl(dto.getSmallImageUrl());
        config.setStatus(dto.getStatus());
        config.setUpdateBy(operator);
        fcmPushConfigMapper.updateById(config);

        // 旧子标记删除
        countryMapper.deleteByConfigId(configId);
        timeMapper.deleteByConfigId(configId);

        //新增国家
        List<FcmPushConfigCountry> countryList = dto.getCountryList().stream().map(item->{
            FcmPushConfigCountry c = new FcmPushConfigCountry();
            c.setConfigId(configId);
            c.setCountryCode(item.getCountryCode());
            c.setCountryName(item.getCountryName());
            return c;
        }).collect(Collectors.toList());
        countryMapper.batchInsert(countryList);

        //新增时间
        List<FcmPushConfigTime> timeList = dto.getTimeList().stream().map(t->{
            FcmPushConfigTime ti = new FcmPushConfigTime();
            ti.setConfigId(configId);
            ti.setPushTime(t);
            return ti;
        }).collect(Collectors.toList());
        timeMapper.batchInsert(timeList);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id){
        FcmPushConfig cfg = fcmPushConfigMapper.selectById(id);
        if(cfg == null) throw new RuntimeException("配置不存在");
        cfg.setIsDeleted(1);
        fcmPushConfigMapper.deleteById(id);
        countryMapper.logicDeleteByConfigId(id);
        timeMapper.logicDeleteByConfigId(id);
    }

    public FcmPushConfigVO getDetail(Long id){
        FcmPushConfig cfg = fcmPushConfigMapper.selectById(id);
        if(cfg == null) return null;
        FcmPushConfigVO vo = convertVO(cfg);
        //国家
        List<FcmPushConfigCountry> countryList = countryMapper.selectByConfigId(id);
        if(!CollectionUtils.isEmpty(countryList)){
            vo.setCountryList(countryList.stream().map(FcmPushConfigCountry::getCountryName).collect(Collectors.toList()));
        }
        //时间
        List<FcmPushConfigTime> timeList = timeMapper.selectByConfigId(id);
        if(!CollectionUtils.isEmpty(timeList)){
            vo.setTimeList(timeList.stream().map(FcmPushConfigTime::getPushTime).collect(Collectors.toList()));
        }
        return vo;
    }

    public List<FcmPushConfigVO> pageList(FcmPushConfig query, PageDTO pageDTO){
        int offset = (pageDTO.getPageNum()-1)*pageDTO.getPageSize();
        List<FcmPushConfig> list = fcmPushConfigMapper.selectPage(query, offset, pageDTO.getPageSize());
        return list.stream().map(this::convertVO).collect(Collectors.toList());
    }

    public int pageCount(FcmPushConfig query){
        return fcmPushConfigMapper.countPage(query);
    }

    private FcmPushConfigVO convertVO(FcmPushConfig cfg){
        FcmPushConfigVO vo = new FcmPushConfigVO();
        vo.setId(cfg.getId());
        vo.setAppName(cfg.getAppName());
        vo.setPackageName(cfg.getPackageName());
        vo.setTitle(cfg.getTitle());
        vo.setDescription(cfg.getDescription());
        vo.setSmallImageUrl(cfg.getSmallImageUrl());
        vo.setBigImageUrl(cfg.getBigImageUrl());
        vo.setStatus(cfg.getStatus());
        vo.setCreateTime(cfg.getCreateTime());

        List<FcmPushConfigCountry> countryList = fcmPushConfigCountryMapper.selectByConfigId(cfg.getId());
        if(!CollectionUtils.isEmpty(countryList)){
            vo.setCountryList(countryList.stream().map(FcmPushConfigCountry::getCountryName).collect(Collectors.toList()));
        }
        List<FcmPushConfigTime> timeList = timeMapper.selectByConfigId(cfg.getId());
        if(!CollectionUtils.isEmpty(timeList)){
            vo.setTimeList(timeList.stream().map(FcmPushConfigTime::getPushTime).collect(Collectors.toList()));
        }
        return vo;
    }
}
