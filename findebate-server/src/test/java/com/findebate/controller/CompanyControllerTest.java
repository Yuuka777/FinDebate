package com.findebate.controller;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 公司列表接口测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyControllerTest {

    @Resource
    private MockMvc mockMvc;

    /**
     * 验证接口返回统一结构与 8 家公司。
     *
     * @throws Exception 请求执行异常
     */
    @Test
    void shouldReturnCompanyList() throws Exception {
        mockMvc.perform(get("/api/v1/companies"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(100)))
                .andExpect(jsonPath("$.data[0].code").value("000001"))
                .andExpect(jsonPath("$.data[0].name").value("平安银行"));
    }
}
