package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.ChatMaterial;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 会话材料快照持久层。
 */
public interface ChatMaterialMapper extends BaseMapper<ChatMaterial> {

    /**
     * 查询会话的全部材料快照，按会话内编号升序。
     *
     * @param sessionId 会话主键
     * @return 材料列表
     */
    List<ChatMaterial> selectBySession(@Param("sessionId") Long sessionId);

    /**
     * 查询会话内已分配的最大编号。
     *
     * @param sessionId 会话主键
     * @return 最大编号，没有记录时返回 0
     */
    int selectMaxSeqNo(@Param("sessionId") Long sessionId);

    /**
     * 幂等插入，会话与报告的组合同已存在时忽略。
     *
     * @param material 材料
     * @return 影响行数
     */
    int insertIgnore(ChatMaterial material);
}
