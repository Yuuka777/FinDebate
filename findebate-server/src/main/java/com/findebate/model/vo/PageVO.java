package com.findebate.model.vo;

import java.util.List;

/**
 * 分页出参。
 *
 * @param total 总条数
 * @param page  当前页码
 * @param size  每页条数
 * @param list  当前页数据
 * @param <T>   数据类型
 */
public record PageVO<T>(long total, int page, int size, List<T> list) {
}
