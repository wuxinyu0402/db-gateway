package com.study.dbgateway.model;

/**
 * 表信息
 *
 * @param name    表名
 * @param type    TABLE 或 VIEW
 * @param comment 表注释
 */
public record TableInfo(String name, String type, String comment) {
}
