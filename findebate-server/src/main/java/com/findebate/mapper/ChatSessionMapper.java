package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.ChatSession;
import org.apache.ibatis.annotations.Param;

/**
 * 对话会话持久层。
 */
public interface ChatSessionMapper extends BaseMapper<ChatSession> {

    /**
     * 原子累加会话用量。
     *
     * @param id       会话主键
     * @param tokens   本次 Token
     * @param messages 本次消息条数
     * @return 影响行数
     */
    int addUsage(@Param("id") Long id, @Param("tokens") int tokens, @Param("messages") int messages);
}
