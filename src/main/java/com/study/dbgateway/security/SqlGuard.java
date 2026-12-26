package com.study.dbgateway.security;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.DescribeStatement;
import net.sf.jsqlparser.statement.ExplainStatement;
import net.sf.jsqlparser.statement.ShowColumnsStatement;
import net.sf.jsqlparser.statement.ShowStatement;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.show.ShowIndexStatement;
import net.sf.jsqlparser.statement.show.ShowTablesStatement;
import net.sf.jsqlparser.statement.update.Update;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL 安全校验。原则：解析失败或无法确认安全的 SQL 一律拒绝。
 */
@Component
public class SqlGuard {

    /** MySQL 可执行注释 /*! ... *&#47; 会被数据库执行，但解析器会当作注释忽略，必须拒绝 */
    private static final Pattern EXECUTABLE_COMMENT = Pattern.compile("/\\*M?!");

    /**
     * 查询语句中禁止出现的关键字：导出文件、加锁、EXPLAIN ANALYZE（会真正执行语句）、读取服务器文件。
     * 直接匹配原始 SQL，字符串或注释中出现也会被拦截（宁可误拦）。
     */
    private static final Pattern QUERY_FORBIDDEN_KEYWORD = Pattern.compile(
            "\\b(INTO|FOR\\s+UPDATE|FOR\\s+SHARE|LOCK\\s+IN\\s+SHARE\\s+MODE|ANALYZE|LOAD_FILE)\\b",
            Pattern.CASE_INSENSITIVE);

    /** JSqlParser 无法解析 SHOW CREATE TABLE/VIEW，单独用严格的正则放行（只允许跟一个表名） */
    private static final Pattern SHOW_CREATE = Pattern.compile(
            "^\\s*SHOW\\s+CREATE\\s+(TABLE|VIEW)\\s+[\\w`.]+\\s*;?\\s*$", Pattern.CASE_INSENSITIVE);

    /**
     * 校验只读语句：只允许 SELECT/SHOW/DESC/EXPLAIN
     */
    public void checkQuery(String sql) {
        if (sql != null && SHOW_CREATE.matcher(sql).matches()) {
            return;
        }
        Statement statement = parseSingle(sql);
        boolean allowed = statement instanceof Select
                || statement instanceof ShowStatement
                || statement instanceof ShowTablesStatement
                || statement instanceof ShowColumnsStatement
                || statement instanceof ShowIndexStatement
                || statement instanceof DescribeStatement
                || statement instanceof ExplainStatement;
        if (!allowed) {
            throw new SqlRejectedException("只允许执行 SELECT/SHOW/DESC/EXPLAIN 语句，当前语句类型：" + typeName(statement));
        }
        Matcher matcher = QUERY_FORBIDDEN_KEYWORD.matcher(sql);
        if (matcher.find()) {
            throw new SqlRejectedException("查询语句中不允许出现 " + matcher.group(1).toUpperCase()
                    + "（禁止导出文件、加锁、EXPLAIN ANALYZE、读取服务器文件）");
        }
    }

    /**
     * 校验写语句：只允许 INSERT/UPDATE/DELETE，且 UPDATE/DELETE 必须带 WHERE
     */
    public void checkUpdate(String sql) {
        Statement statement = parseSingle(sql);
        if (statement instanceof Update update) {
            if (update.getWhere() == null) {
                throw new SqlRejectedException("UPDATE 语句必须带 WHERE 条件");
            }
        } else if (statement instanceof Delete delete) {
            if (delete.getWhere() == null) {
                throw new SqlRejectedException("DELETE 语句必须带 WHERE 条件");
            }
        } else if (!(statement instanceof Insert)) {
            throw new SqlRejectedException("只允许执行 INSERT/UPDATE/DELETE 语句，当前语句类型：" + typeName(statement));
        }
    }

    /**
     * 解析 SQL，并要求只能是单条语句
     */
    private Statement parseSingle(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new SqlRejectedException("SQL 不能为空");
        }
        if (EXECUTABLE_COMMENT.matcher(sql).find()) {
            throw new SqlRejectedException("不允许使用 MySQL 可执行注释 /*! ... */");
        }
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (JSQLParserException e) {
            throw new SqlRejectedException("SQL 解析失败，请检查语法或改用更标准的写法：" + firstLine(e));
        }
        if (statements == null || statements.size() != 1) {
            throw new SqlRejectedException("只允许执行单条 SQL 语句");
        }
        return statements.get(0);
    }

    private String typeName(Statement statement) {
        return statement.getClass().getSimpleName();
    }

    /**
     * 解析异常信息很长（包含所有期望的 token），只取第一行
     */
    private String firstLine(Exception e) {
        Throwable root = e.getCause() != null ? e.getCause() : e;
        String message = String.valueOf(root.getMessage()).strip();
        int index = message.indexOf('\n');
        return index > 0 ? message.substring(0, index).strip() : message;
    }
}
