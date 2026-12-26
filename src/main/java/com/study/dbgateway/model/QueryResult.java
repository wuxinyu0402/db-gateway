package com.study.dbgateway.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 查询结果，列名只出现一次以节省 token
 *
 * @param columns   列名
 * @param rows      数据行
 * @param rowCount  返回行数
 * @param truncated 是否因超过最大行数被截断
 * @param elapsedMs 耗时（毫秒）
 * @param message   提示信息，截断时给出
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record QueryResult(List<String> columns, List<List<Object>> rows, int rowCount, boolean truncated,
                          long elapsedMs, String message) {
}
