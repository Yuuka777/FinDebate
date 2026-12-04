package com.findebate.datasource;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据源加载测试。
 */
@SpringBootTest
class CompanyRepositoryTest {

    @Resource
    private CompanyRepository companyRepository;

    /**
     * 验证 8 家公司全部加载，且年度升序、同业代码有效。
     */
    @Test
    void shouldLoadAllCompaniesWithValidData() {
        //读取全部公司
        List<CompanyData> companies = companyRepository.findAll();
        assertTrue(companies.size() >= 100);
        assertEquals("000001", companies.getFirst().getCode());

        //逐家检查年度条数、年度顺序与同业引用
        for (CompanyData data : companies) {
            assertEquals(3, data.getAnnual().size(), data.getCode() + " 年度条数不对");
            assertTrue(data.getAnnual().getFirst().getYear() < data.getAnnual().getLast().getYear(),
                    data.getCode() + " 年度未升序");
            assertNotNull(data.getQuote().getPrice());
            data.getPeers().forEach(peer -> assertTrue(companyRepository.contains(peer),
                    data.getCode() + " 的同业 " + peer + " 未收录"));
        }
    }

    /**
     * 验证按代码查询命中与未命中。
     */
    @Test
    void shouldFindCompanyByCode() {
        //命中已收录代码
        CompanyData maotai = companyRepository.find("600519");
        assertNotNull(maotai);
        assertEquals("贵州茅台", maotai.getName());
        //未收录代码返回 null
        assertNull(companyRepository.find("999999"));
    }
}
