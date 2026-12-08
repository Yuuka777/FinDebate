package com.findebate.service;

import com.findebate.common.enums.PerspectiveType;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.model.vo.PerspectiveVO;

import java.util.List;

/**
 * 单视角分析业务接口。
 */
public interface PerspectiveAnalysisService {

    /**
     * 对指定任务的公司执行单个视角分析。
     *
     * @param taskId      任务主键
     * @param perspective 分析视角
     * @param options     生成参数
     * @return 视角分析结果
     */
    PerspectiveVO analyze(Long taskId, PerspectiveType perspective, GenerationOptions options);

    /**
     * 查询任务已保存的视角结果。
     *
     * @param taskId 任务主键
     * @return 视角结果列表，没有记录时返回空列表
     */
    List<PerspectiveVO> listPerspectives(Long taskId);
}
