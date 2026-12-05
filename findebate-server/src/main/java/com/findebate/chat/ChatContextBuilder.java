package com.findebate.chat;

import com.findebate.common.json.JsonCodec;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.ReportVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 把选中的报告拼成对话材料，全量送入不压缩。
 */
@Slf4j
@Component
public class ChatContextBuilder {

    @Resource
    private JsonCodec jsonCodec;

    /**
     * 构造报告材料。
     *
     * @param tasks 选中的报告所属任务
     * @return 材料文本，单份报告之间以空行分隔
     */
    public String build(List<AnalysisTask> tasks) {
        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (AnalysisTask task : tasks) {
            ReportVO report = parse(task);
            if (report == null) {
                continue;
            }
            builder.append("[报告").append(index).append("] ")
                    .append(task.getCompanyCode()).append(" ").append(task.getCompanyName())
                    .append(" · 结论").append(report.conclusionName());
            if (report.priceRange() != null && report.priceRange().balanced() != null) {
                builder.append(" · 稳健档 ").append(report.priceRange().balanced());
            }
            builder.append('\n');
            builder.append("正文：\n").append(StringUtils.defaultString(report.markdown())).append('\n');
            builder.append("镜像测试：").append(StringUtils.defaultString(report.mirrorTest())).append('\n');
            builder.append("关键矛盾：").append(StringUtils.defaultString(report.keyTension())).append('\n');
            builder.append("视角：\n");
            if (report.perspectives() != null) {
                for (PerspectiveVO view : report.perspectives()) {
                    builder.append("- ").append(view.name()).append(" ").append(view.score())
                            .append("：").append(StringUtils.defaultString(view.claim()));
                    if (view.arguments() != null && !view.arguments().isEmpty()) {
                        builder.append("（论据：").append(view.arguments().getFirst()).append("）");
                    }
                    builder.append('\n');
                }
            }
            builder.append('\n');
            index++;
        }
        return builder.toString();
    }

    /**
     * 解析任务的报告 JSON。
     *
     * @param task 任务
     * @return 报告，解析失败返回 null
     */
    private ReportVO parse(AnalysisTask task) {
        if (StringUtils.isBlank(task.getReportJson())) {
            log.warn("报告内容为空，跳过，taskId={}", task.getId());
            return null;
        }
        try {
            return jsonCodec.parse(task.getReportJson(), ReportVO.class);
        } catch (RuntimeException e) {
            log.warn("报告解析失败，taskId={}，reason={}", task.getId(), e.getMessage());
            return null;
        }
    }
}
