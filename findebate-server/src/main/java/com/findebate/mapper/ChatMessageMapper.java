package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.ChatMessage;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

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

    /**
     * 查询指定序号之后的消息，按序号升序返回。
     *
     * @param sessionId 会话主键
     * @param afterSeq  起始序号，结果只包含更大的序号
     * @param limit     条数上限
     * @return 消息列表
     */
    List<ChatMessage> selectRecentAfterSeq(@Param("sessionId") Long sessionId,
                                           @Param("afterSeq") int afterSeq,
                                           @Param("limit") int limit);

    /**
     * 查询会话的全部消息，按序号升序返回。
     *
     * @param sessionId 会话主键
     * @return 消息列表
     */
    List<ChatMessage> selectBySession(@Param("sessionId") Long sessionId);

    /**
     * 查询会话内最大序号。
     *
     * @param sessionId 会话主键
     * @return 最大序号，没有记录时返回 0
     */
    int selectMaxSeq(@Param("sessionId") Long sessionId);

    /**
     * 幂等插入，序号冲突时忽略。
     *
     * @param message 消息
     * @return 影响行数
     */
    int insertIgnore(ChatMessage message);

    /**
     * 汇总会话消息条数与用量。
     *
     * @param sessionId 会话主键
     * @return messageCount 与 tokenUsed
     */
    Map<String, Object> summaryBySession(@Param("sessionId") Long sessionId);

    /**
     * 查询会话中最近一次带引用的用户消息的引用 id。
     *
     * @param sessionId 会话主键
     * @return 逗号分隔的报告 id，没有时返回 null
     */
    String selectLastReferIds(@Param("sessionId") Long sessionId);
}
