package com.study.dbgateway.model;

import java.util.List;

/**
 * 表结构
 */
public record TableDetail(String table, List<Column> columns, List<Index> indexes) {

    /**
     * 字段
     *
     * @param name          字段名
     * @param type          类型，如 VARCHAR(64)、DECIMAL(10,2)
     * @param nullable      是否允许为空
     * @param defaultValue  默认值
     * @param comment       字段注释
     * @param autoIncrement 是否自增
     */
    public record Column(String name, String type, boolean nullable, String defaultValue, String comment,
                         boolean autoIncrement) {
    }

    /**
     * 索引
     *
     * @param name    索引名
     * @param unique  是否唯一
     * @param columns 索引字段（按顺序）
     */
    public record Index(String name, boolean unique, List<String> columns) {
    }
}
