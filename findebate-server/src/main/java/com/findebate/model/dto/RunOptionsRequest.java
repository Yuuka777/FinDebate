package com.findebate.model.dto;

import lombok.Data;

/**
 * 运行参数请求体，两个字段都可缺省。
 */
@Data
public class RunOptionsRequest {

    /**
     * 是否开启思考模式，缺省为关闭
     */
    private Boolean thinking;

    /**
     * 输出档位，取 LOW / MID / HIGH，缺省为标准档
     */
    private String level;

    /**
     * 转换为生成参数。
     *
     * @return 生成参数
     */
    public GenerationOptions toOptions() {
        return GenerationOptions.of(thinking, level);
    }
}
