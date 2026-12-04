package com.findebate.service;

import com.findebate.model.vo.CompanyVO;

import java.util.List;

/**
 * 公司数据业务接口。
 */
public interface CompanyService {

    /**
     * 查询数据源收录的公司列表。
     *
     * @return 公司列表，按代码排序
     */
    List<CompanyVO> listCompanies();
}
