package com.study.dbgateway.config;

/**
 * 数据源权限
 */
public enum Permission {

    /** 只允许 SELECT/SHOW/DESC/EXPLAIN */
    READ_ONLY,

    /** 额外允许 INSERT/UPDATE/DELETE（仍禁止 DDL 和无 WHERE 的 UPDATE/DELETE） */
    READ_WRITE
}
