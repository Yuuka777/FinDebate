package com.findebate.common.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * JSON 编解码入口，全局共用容器中的 ObjectMapper。
 */
@Component
public class JsonCodec {

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 把对象序列化为 JSON 字符串。
     *
     * @param value 待序列化对象
     * @return JSON 字符串
     * @throws IllegalStateException 序列化失败时抛出
     */
    public String toJson(Object value) {
        //交给容器中的 ObjectMapper 统一按全局配置序列化
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON 序列化失败：" + e.getOriginalMessage(), e);
        }
    }

    /**
     * 把 JSON 字符串反序列化为指定类型。
     *
     * @param json JSON 字符串
     * @param type 目标类型
     * @param <T>  目标类型
     * @return 反序列化结果
     * @throws IllegalStateException 反序列化失败时抛出
     */
    public <T> T parse(String json, Class<T> type) {
        //按显式指定的目标类型反序列化
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON 解析失败：" + e.getOriginalMessage(), e);
        }
    }
}
