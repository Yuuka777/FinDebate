package com.findebate.service.impl;

import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyRepository;
import com.findebate.model.vo.CompanyVO;
import com.findebate.service.CompanyService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 公司数据业务实现。
 */
@Slf4j
@Service
public class CompanyServiceImpl implements CompanyService {

    @Resource
    private CompanyRepository companyRepository;

    /**
     * 查询数据源收录的公司列表。
     *
     * @return 公司列表，按代码排序
     */
    @Override
    public List<CompanyVO> listCompanies() {
        //读取内存中的全部公司数据
        List<CompanyData> companies = companyRepository.findAll();
        //转换为接口出参
        List<CompanyVO> result = companies.stream()
                .map(data -> new CompanyVO(data.getCode(), data.getName(), data.getIndustry(), data.getAsOf()))
                .toList();
        //记录返回条数
        log.info("公司列表查询完成，条数={}", result.size());
        //返回出参
        return result;
    }
}
