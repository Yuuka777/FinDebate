package com.findebate.model.vo;

import com.findebate.common.enums.Conclusion;

import java.util.List;

/**
 * 结构化报告，report 事件与查询接口返回同一对象。
 *
 * @param conclusion     最终结论
 * @param conclusionName 结论中文名
 * @param markdown       报告正文
 * @param mirrorTest     镜像测试
 * @param keyTension     关键矛盾
 * @param priceRange     三档价格区间
 * @param perspectives   四个视角结果
 * @param debate         辩论结果，未触发时为空
 * @param tokenUsed      全任务消耗 Token
 * @param degraded       是否降级
 * @param degradeReasons 降级原因
 * @param disclaimer     免责声明
 * @param finishTime     完成时间
 */
public record ReportVO(Conclusion conclusion, String conclusionName, String markdown, String mirrorTest,
                       String keyTension,
                       PriceRange priceRange, List<PerspectiveVO> perspectives, DebateVO debate,
                       int tokenUsed, boolean degraded, List<String> degradeReasons,
                       String disclaimer, String finishTime) {
}
