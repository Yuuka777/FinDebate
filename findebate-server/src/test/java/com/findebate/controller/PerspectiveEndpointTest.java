package com.findebate.controller;

import com.findebate.common.enums.PerspectiveType;
import com.findebate.model.vo.PerspectiveVO;
import com.findebate.service.PerspectiveAnalysisService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 单视角接口测试，业务层用替身，避免真实调用。
 */
@SpringBootTest
@AutoConfigureMockMvc
class PerspectiveEndpointTest {

    @Resource
    private MockMvc mockMvc;

    @MockitoBean
    private PerspectiveAnalysisService perspectiveAnalysisService;

    /**
     * 验证接口返回结构。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnPerspectiveResult() throws Exception {
        when(perspectiveAnalysisService.analyze(eq(1L), eq(PerspectiveType.VALUATION), any()))
                .thenReturn(new PerspectiveVO("VALUATION", "估值财务", new BigDecimal("2.0"), "价格已透支增长",
                        List.of("市盈率 18.57 倍（source: 600519.valuation）"), "忽略分红", 1200, 8000));

        mockMvc.perform(post("/api/v1/analysis/tasks/1/perspectives/VALUATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.perspective").value("VALUATION"))
                .andExpect(jsonPath("$.data.score").value(2.0))
                .andExpect(jsonPath("$.data.tokenUsed").value(1200));
    }

    /**
     * 验证非法视角代码被拒绝。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldRejectUnknownPerspective() throws Exception {
        mockMvc.perform(post("/api/v1/analysis/tasks/1/perspectives/UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PARAM_INVALID"));
    }

    /**
     * 验证查询已保存的视角结果。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnSavedPerspectives() throws Exception {
        when(perspectiveAnalysisService.listPerspectives(1L)).thenReturn(List.of(
                new PerspectiveVO("BUSINESS", "商业模式", new BigDecimal("4.6"), "护城河稳固",
                        List.of("毛利率 91.93%"), "渠道库存", 3049, 0)));

        mockMvc.perform(get("/api/v1/analysis/tasks/1/perspectives"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].perspective").value("BUSINESS"))
                .andExpect(jsonPath("$.data[0].tokenUsed").value(3049));
    }
}
