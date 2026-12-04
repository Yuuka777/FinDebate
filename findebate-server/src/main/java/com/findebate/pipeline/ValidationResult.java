package com.findebate.pipeline;

import java.util.List;

/**
 * 数值校验结果。
 *
 * @param passed     是否通过
 * @param checked    校验的数字个数
 * @param violations 无来源的数字说明
 */
public record ValidationResult(boolean passed, int checked, List<String> violations) {
}
