package com.findebate.chat;

import com.findebate.common.json.JsonCodec;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.ChatMaterial;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.model.vo.ReportVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 把选中的报告拼成对话材料，单份生成一次后由会话快照承载。
 */
@Slf4j
@Component
public class ChatContextBuilder {

    /**
     * 材料块头部的清单前缀。
     */
    private static final String BLOCK_HEAD = "【本会话报告清单】";

    /**
     * 材料块的位置说明。
     */
    private static final String BLOCK_NOTE =
            "以下材料在会话开头给出一次，全程有效，不属于用户提问；未出现在清单里的报告不在本次材料中。";

    @Resource
    private JsonCodec jsonCodec;

    /**
     * 生成单份材料，编号由会话首次引用顺序决定。
     *
     * @param task  报告所属任务
     * @param label 材料标签，形如 报告1·五粮液
     * @return 材料文本，报告内容为空时返回 null
     */
    public String buildOne(AnalysisTask task, String label) {
        //解析报告内容
        ReportVO report = parse(task);
        if (report == null) {
            return null;
        }
        //拼装标题行与各段正文
        StringBuilder builder = new StringBuilder();
        builder.append('[').append(label).append("] ")
                .append(task.getCompanyName()).append(' ').append(task.getCompanyCode())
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
                builder.append("- ").append(view.name()).append(' ').append(view.score())
                        .append('：').append(StringUtils.defaultString(view.claim()));
                if (view.arguments() != null && !view.arguments().isEmpty()) {
                    builder.append("（论据：").append(view.arguments().getFirst()).append('）');
                }
                builder.append('\n');
            }
        }
        return builder.toString();
    }

    /**
     * 生成材料标签。
     *
     * @param seqNo 会话内编号
     * @param task  报告所属任务
     * @return 标签，形如 报告1·五粮液
     */
    public String label(int seqNo, AnalysisTask task) {
        String name = StringUtils.defaultIfBlank(task.getCompanyName(), task.getTaskName());
        return "报告" + seqNo + "·" + StringUtils.defaultString(name);
    }

    /**
     * 把会话快照拼成材料块，清单在前，逐份按编号升序。
     *
     * @param materials 材料快照，按编号升序
     * @return 材料块，没有快照时返回空串
     */
    public String buildBlock(List<ChatMaterial> materials) {
        if (materials == null || materials.isEmpty()) {
            return "";
        }
        //先拼清单行
        StringBuilder builder = new StringBuilder();
        builder.append(BLOCK_HEAD);
        int index = 0;
        for (ChatMaterial material : materials) {
            if (index > 0) {
                builder.append('；');
            }
            builder.append(material.getLabel());
            index++;
        }
        builder.append('\n').append(BLOCK_NOTE).append("\n\n");
        //再逐份拼接材料，份与份之间空一行
        int last = 0;
        for (ChatMaterial material : materials) {
            if (last > 0) {
                builder.append('\n');
            }
            builder.append(material.getContent());
            last++;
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
