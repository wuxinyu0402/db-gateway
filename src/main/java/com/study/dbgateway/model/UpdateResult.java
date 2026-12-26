package com.study.dbgateway.model;

/**
 * 写操作结果
 *
 * @param affectedRows 影响行数
 * @param elapsedMs    耗时（毫秒）
 */
public record UpdateResult(int affectedRows, long elapsedMs) {
}
