package com.ivtms.service;

import com.ivtms.entity.SystemSetting;
import com.ivtms.repository.SystemSettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SettingsService {

    @Autowired
    private SystemSettingRepository settingRepository;

    public List<SystemSetting> getAllSettings() {
        return settingRepository.findAll();
    }

    public String getSettingValue(String key, String defaultValue) {
        return settingRepository.findByKey(key)
                .map(SystemSetting::getValue)
                .orElse(defaultValue);
    }

    @Transactional
    public void updateSettings(Map<String, String> settings) {
        settings.forEach((key, value) -> {
            SystemSetting setting = settingRepository.findByKey(key)
                    .orElse(SystemSetting.builder().key(key).build());
            setting.setValue(value);
            settingRepository.save(setting);
        });
    }

    public Map<String, String> getSettingsAsMap() {
        return getAllSettings().stream()
                .collect(Collectors.toMap(SystemSetting::getKey, SystemSetting::getValue));
    }
}
