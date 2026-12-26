package com.study.dbgateway.model;

import com.study.dbgateway.config.Permission;

/**
 * 数据源信息（不包含 URL 和账密）
 */
public record DataSourceInfo(String name, String description, Permission permission, int maxRows,
                             int queryTimeoutSeconds) {
}
