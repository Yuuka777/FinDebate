package com.findebate.controller;

import com.findebate.model.vo.StageUsageVO;
import com.findebate.model.vo.UsageVO;
import com.findebate.service.AnalysisRunService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用量接口测试，业务层用替身。
 */
@SpringBootTest
@AutoConfigureMockMvc
class UsageEndpointTest {

    @Resource
    private MockMvc mockMvc;

    @MockitoBean
    private AnalysisRunService analysisRunService;

    /**
     * 验证用量汇总结构。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnUsageSummary() throws Exception {
        when(analysisRunService.getUsage(1L)).thenReturn(new UsageVO(1L, 3, 3000, 900, 3900, 30000,
                List.of(new StageUsageVO("RESEARCH", "研究", 2, 2000, 600, 2600))));

        mockMvc.perform(get("/api/v1/analysis/tasks/1/usage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTokens").value(3900))
                .andExpect(jsonPath("$.data.stages[0].name").value("研究"))
                .andExpect(jsonPath("$.data.budget").value(30000));
    }
}
