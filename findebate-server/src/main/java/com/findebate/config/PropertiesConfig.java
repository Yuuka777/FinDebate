package com.findebate.config;

import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Configuration;

/**
 * 配置绑定扫描：注册 properties 包下的配置类。
 */
@Configuration
@ConfigurationPropertiesScan(PropertiesConfig.PROPERTIES_PACKAGE)
public class PropertiesConfig {

    /**
     * 配置类所在包
     */
    public static final String PROPERTIES_PACKAGE = "com.findebate.properties";
}
