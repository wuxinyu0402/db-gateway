package com.study.dbgateway.security;

/**
 * SQL 被安全规则拦截
 */
public class SqlRejectedException extends RuntimeException {

    public SqlRejectedException(String message) {
        super(message);
    }
}
