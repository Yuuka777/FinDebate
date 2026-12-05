package com.findebate.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.findebate.model.entity.IndustryRule;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 行业规则持久层。
 */
public interface IndustryRuleMapper extends BaseMapper<IndustryRule> {

    /**
     * 查询指定行业的启用规则。
     *
     * @param industry 行业名
     * @return 规则文本列表，按展示顺序排列
     */
    List<String> selectTextsByIndustry(@Param("industry") String industry);
}
