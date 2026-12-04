package com.findebate.controller;

import com.findebate.common.result.ApiResult;
import com.findebate.model.vo.CompanyVO;
import com.findebate.service.CompanyService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公司数据接口。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/companies")
public class CompanyController {

    @Resource
    private CompanyService companyService;

    /**
     * 查询数据源收录的公司列表。
     *
     * @return 公司列表
     */
    @GetMapping
    public ApiResult<List<CompanyVO>> listCompanies() {
        //记录公司列表查询日志
        log.info("查询公司列表");
        //调用业务层查询并返回
        return ApiResult.success(companyService.listCompanies());
    }
}
