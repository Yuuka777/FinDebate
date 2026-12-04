package com.findebate.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.findebate.common.enums.PerspectiveType;
import com.findebate.common.enums.Stage;
import com.findebate.common.enums.TaskStatus;
import com.findebate.model.dto.TaskPageQuery;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.DebateRecord;
import com.findebate.model.entity.LlmCallLog;
import com.findebate.model.entity.PerspectiveResult;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 持久层连通性测试，覆盖增删改查与唯一键覆盖写入。
 */
@SpringBootTest
@Transactional
class MapperSmokeTest {

    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private PerspectiveResultMapper perspectiveResultMapper;
    @Resource
    private DebateRecordMapper debateRecordMapper;
    @Resource
    private LlmCallLogMapper llmCallLogMapper;

    /**
     * 验证任务插入、读取、条件更新与分页查询。
     */
    @Test
    void analysisTaskShouldBeInsertedAndUpdated() {
        //插入一条待执行任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("TEST01");
        task.setCompanyName("贵州茅台");
        task.setTaskName("测试任务");
        task.setStatus(TaskStatus.CREATED);
        task.setTokenUsed(0);
        task.setDegraded(false);
        assertEquals(1, analysisTaskMapper.insert(task));
        assertNotNull(task.getId());

        //按主键读取，枚举字段能正常转换
        AnalysisTask saved = analysisTaskMapper.selectById(task.getId());
        assertEquals(TaskStatus.CREATED, saved.getStatus());
        assertNull(saved.getFinalConclusion());

        //当前状态匹配时更新成功，再次更新影响行数为 0
        assertEquals(1, analysisTaskMapper.updateStatusIfMatch(task.getId(),
                TaskStatus.RESEARCHING.name(), List.of(TaskStatus.CREATED.name())));
        assertEquals(0, analysisTaskMapper.updateStatusIfMatch(task.getId(),
                TaskStatus.SYNTHESIZING.name(), List.of(TaskStatus.CREATED.name())));

        //分页查询能按条件过滤
        TaskPageQuery query = new TaskPageQuery();
        query.setCompanyCode("TEST01");
        IPage<AnalysisTask> page = analysisTaskMapper.selectTaskPage(new Page<>(1, 10), query);
        assertEquals(1, page.getRecords().size());
        assertEquals(TaskStatus.RESEARCHING, page.getRecords().getFirst().getStatus());
    }

    /**
     * 验证视角结果重复写入时覆盖旧记录。
     */
    @Test
    void perspectiveResultShouldBeOverwrittenByUniqueKey() {
        //同任务同视角写入两次
        PerspectiveResult first = buildPerspective(1L, PerspectiveType.BUSINESS, "4.0");
        perspectiveResultMapper.upsert(first);
        PerspectiveResult second = buildPerspective(1L, PerspectiveType.BUSINESS, "4.5");
        perspectiveResultMapper.upsert(second);

        //只保留一条，分数字段被覆盖
        List<PerspectiveResult> results = perspectiveResultMapper.selectByTaskId(1L);
        assertEquals(1, results.size());
        assertEquals(0, new BigDecimal("4.5").compareTo(results.getFirst().getScore()));
        assertEquals(PerspectiveType.BUSINESS, results.getFirst().getPerspective());
    }

    /**
     * 验证辩论记录与调用台账的写入与读取。
     */
    @Test
    void debateRecordAndCallLogShouldBeReadable() {
        //写入辩论记录
        DebateRecord record = new DebateRecord();
        record.setTaskId(2L);
        record.setFocus("长期确定性(4.5) 与 估值财务(2.0) 的结论冲突");
        record.setTriggerReason("SCORE_GAP");
        record.setBullArgs("[\"a\"]");
        record.setBearArgs("[\"b\"]");
        record.setTokenUsed(100);
        assertEquals(1, debateRecordMapper.upsert(record));
        assertNotNull(debateRecordMapper.selectByTaskId(2L));

        //写入调用台账
        LlmCallLog callLog = new LlmCallLog();
        callLog.setTaskId(2L);
        callLog.setStage(Stage.RESEARCH);
        callLog.setAgent(PerspectiveType.VALUATION.name());
        callLog.setModel("deepseek-v4.1-flash-1017");
        callLog.setInputTokens(800);
        callLog.setOutputTokens(200);
        callLog.setTotalTokens(1000);
        callLog.setEstimated(false);
        callLog.setSuccess(true);
        callLog.setDurationMs(1200);
        assertEquals(1, llmCallLogMapper.insert(callLog));

        //按任务读取台账
        List<LlmCallLog> logs = llmCallLogMapper.selectByTaskId(2L);
        assertEquals(1, logs.size());
        assertEquals(Stage.RESEARCH, logs.getFirst().getStage());
    }

    /**
     * 构造指定评分与论据的视角结果。
     *
     * @param taskId      任务主键
     * @param type        视角
     * @param score       评分
     * @return 视角结果
     */
    private PerspectiveResult buildPerspective(Long taskId, PerspectiveType type, String score) {
        PerspectiveResult result = new PerspectiveResult();
        result.setTaskId(taskId);
        result.setPerspective(type);
        result.setScore(new BigDecimal(score));
        result.setHeadline("护城河成立");
        result.setArguments("[\"毛利率 91.2%\"]");
        result.setBlindSpot("把渠道囤货误认为真实需求");
        result.setTokenUsed(600);
        return result;
    }
}
