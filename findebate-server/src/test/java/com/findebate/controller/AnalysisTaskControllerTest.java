package com.findebate.controller;

import com.findebate.common.enums.TaskStatus;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.model.entity.AnalysisTask;
import com.jayway.jsonpath.JsonPath;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 任务接口测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnalysisTaskControllerTest {

    /**
     * 创建合法任务的请求体。
     */
    private static final String CREATE_BODY = "{\"companyCode\":\"600519\"}";

    @Resource
    private MockMvc mockMvc;
    @Resource
    private AnalysisTaskMapper analysisTaskMapper;

    /**
     * 验证创建任务后能查到详情。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldCreateTaskAndQueryDetail() throws Exception {
        //创建任务
        String body = mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.statusName").value("已创建"))
                .andExpect(jsonPath("$.data.companyName").value("贵州茅台"))
                .andExpect(jsonPath("$.data.taskName").value(containsString("贵州茅台")))
                .andExpect(jsonPath("$.data.progress").value(0))
                .andExpect(jsonPath("$.data.tokenUsed").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        //按主键查详情
        Integer taskId = JsonPath.read(body, "$.data.id");
        mockMvc.perform(get("/api/v1/analysis/tasks/{id}", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(taskId))
                .andExpect(jsonPath("$.data.createTime").isNotEmpty());
    }



    /**
     * 验证重命名成功并持久化。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldRenameTask() throws Exception {
        //创建任务
        String body = mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Integer taskId = JsonPath.read(body, "$.data.id");

        //重命名
        mockMvc.perform(put("/api/v1/analysis/tasks/{id}/name", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskName\":\"茅台 深度复盘\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taskName").value("茅台 深度复盘"));

        //详情确认
        mockMvc.perform(get("/api/v1/analysis/tasks/{id}", taskId))
                .andExpect(jsonPath("$.data.taskName").value("茅台 深度复盘"));
    }

    /**
     * 验证空任务名被拦截。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldRejectBlankTaskName() throws Exception {
        String body = mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Integer taskId = JsonPath.read(body, "$.data.id");

        mockMvc.perform(put("/api/v1/analysis/tasks/{id}/name", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PARAM_INVALID"));
    }

    /**
     * 验证重命名不存在的任务返回 404。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnNotFoundWhenRenameMissingTask() throws Exception {
        mockMvc.perform(put("/api/v1/analysis/tasks/{id}/name", 99999999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskName\":\"任意名称\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
    }

    /**
     * 验证删除任务后无法再查询。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldDeleteTask() throws Exception {
        //创建任务
        String body = mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Integer taskId = JsonPath.read(body, "$.data.id");

        //删除
        mockMvc.perform(delete("/api/v1/analysis/tasks/{id}", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));

        //再查返回 404
        mockMvc.perform(get("/api/v1/analysis/tasks/{id}", taskId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
    }

    /**
     * 验证执行中的任务不允许删除。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldRejectDeleteRunningTask() throws Exception {
        //插入一条执行中的任务
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName("运行中任务");
        task.setStatus(TaskStatus.RESEARCHING);
        task.setTokenUsed(0);
        task.setDegraded(false);
        analysisTaskMapper.insert(task);

        mockMvc.perform(delete("/api/v1/analysis/tasks/{id}", task.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_ALREADY_RUNNING"));
    }

    /**
     * 验证数据源未收录的公司被拒绝。
     *
     * @throws Exception 请求执行异常
     */
    /**
     * 验证自定义任务名原样保存。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldUseProvidedTaskName() throws Exception {
        mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyCode\":\"600519\",\"taskName\":\"茅台深度复盘\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taskName").value("茅台深度复盘"));
    }

    @Test
    void shouldRejectUnsupportedCompany() throws Exception {
        mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyCode\":\"999999\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMPANY_NOT_SUPPORTED"));
    }

    /**
     * 验证空公司代码被参数校验拦截。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldRejectBlankCompanyCode() throws Exception {
        mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyCode\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PARAM_INVALID"));
    }

    /**
     * 验证任务不存在时返回 404。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnNotFoundForMissingTask() throws Exception {
        mockMvc.perform(get("/api/v1/analysis/tasks/{id}", 99999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
    }

    /**
     * 验证列表分页与条件过滤。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnTaskPage() throws Exception {
        //先创建一条任务
        mockMvc.perform(post("/api/v1/analysis/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andExpect(status().isOk());

        //按公司代码查询列表
        mockMvc.perform(get("/api/v1/analysis/tasks")
                        .param("companyCode", "600519")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.list[0].companyCode").value("600519"));
    }

    /**
     * 验证每页条数超过上限时被参数校验拦截。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldRejectOversizedPage() throws Exception {
        mockMvc.perform(get("/api/v1/analysis/tasks").param("size", "100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PARAM_INVALID"));
    }
}
