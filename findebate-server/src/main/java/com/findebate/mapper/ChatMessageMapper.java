package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.ChatMessage;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 对话消息持久层。
 */
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {

    /**
     * 查询会话最近的若干条消息，按时间升序返回。
     *
     * @param sessionId 会话主键
     * @param limit     条数上限
     * @return 消息列表
     */
    List<ChatMessage> selectRecent(@Param("sessionId") Long sessionId, @Param("limit") int limit);
}
