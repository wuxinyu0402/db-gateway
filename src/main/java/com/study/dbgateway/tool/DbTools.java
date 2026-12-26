package com.study.dbgateway.tool;

import com.study.dbgateway.audit.AuditLogger;
import com.study.dbgateway.model.DataSourceInfo;
import com.study.dbgateway.model.QueryResult;
import com.study.dbgateway.model.TableDetail;
import com.study.dbgateway.model.TableInfo;
import com.study.dbgateway.model.UpdateResult;
import com.study.dbgateway.security.SqlRejectedException;
import com.study.dbgateway.service.QueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 暴露给 AI 的 MCP 工具，每次调用都会记录审计日志
 */
@Component
public class DbTools {

    private static final Logger log = LoggerFactory.getLogger(DbTools.class);

    private final QueryService queryService;

    private final AuditLogger auditLogger;

    public DbTools(QueryService queryService, AuditLogger auditLogger) {
        this.queryService = queryService;
        this.auditLogger = auditLogger;
    }

    @Tool(name = "list_datasources",
            description = "列出可用的数据源：名称、描述、权限（READ_ONLY/READ_WRITE）、最大返回行数、查询超时秒数。其他工具都需要传入这里返回的数据源名称。")
    public List<DataSourceInfo> listDataSources() {
        return audited("list_datasources", null, null, queryService::listDataSources, List::size);
    }

    @Tool(name = "list_tables", description = "列出指定数据源当前库中的表和视图，包含表注释。")
    public List<TableInfo> listTables(
            @ToolParam(description = "数据源名称，来自 list_datasources") String datasource) {
        return audited("list_tables", datasource, null, () -> queryService.listTables(datasource), List::size);
    }

    @Tool(name = "describe_table", description = "查看表结构：字段名、类型、是否可空、默认值、注释、是否自增，以及索引。")
    public TableDetail describeTable(
            @ToolParam(description = "数据源名称，来自 list_datasources") String datasource,
            @ToolParam(description = "表名") String table) {
        return audited("describe_table", datasource, "table=" + table,
                () -> queryService.describeTable(datasource, table), detail -> detail.columns().size());
    }

    @Tool(name = "execute_query",
            description = "执行只读 SQL（MySQL 语法），只允许单条 SELECT/SHOW/DESC/EXPLAIN。"
                    + "结果超过数据源的最大行数会被截断（truncated=true），请尽量用 WHERE/LIMIT 缩小范围、只查询需要的列。"
                    + "返回格式：columns 为列名，rows 为二维数组。")
    public QueryResult executeQuery(
            @ToolParam(description = "数据源名称，来自 list_datasources") String datasource,
            @ToolParam(description = "单条只读 SQL") String sql) {
        return audited("execute_query", datasource, sql,
                () -> queryService.query(datasource, sql), QueryResult::rowCount);
    }

    @Tool(name = "execute_update",
            description = "执行写 SQL（MySQL 语法），只允许单条 INSERT/UPDATE/DELETE，且仅对权限为 READ_WRITE 的数据源生效。"
                    + "UPDATE/DELETE 必须带 WHERE 条件，禁止任何 DDL。返回影响行数。")
    public UpdateResult executeUpdate(
            @ToolParam(description = "数据源名称，来自 list_datasources") String datasource,
            @ToolParam(description = "单条 INSERT/UPDATE/DELETE 语句") String sql) {
        return audited("execute_update", datasource, sql,
                () -> queryService.update(datasource, sql), UpdateResult::affectedRows);
    }

    /**
     * 执行调用并记录审计日志
     */
    private <T> T audited(String tool, String datasource, String sql, Call<T> call, ToIntFunction<T> rowCounter) {
        long start = System.currentTimeMillis();
        try {
            T result = call.run();
            auditLogger.log(tool, datasource, sql, AuditLogger.SUCCESS, null,
                    rowCounter.applyAsInt(result), System.currentTimeMillis() - start);
            return result;
        } catch (SqlRejectedException e) {
            auditLogger.log(tool, datasource, sql, AuditLogger.BLOCKED, e.getMessage(), null, System.currentTimeMillis() - start);
            throw e;
        } catch (Exception e) {
            log.warn("工具调用失败，tool={}, datasource={}", tool, datasource, e);
            auditLogger.log(tool, datasource, sql, AuditLogger.ERROR, e.getMessage(), null, System.currentTimeMillis() - start);
            throw new IllegalStateException("执行失败：" + e.getMessage(), e);
        }
    }

    @FunctionalInterface
    private interface Call<T> {
        T run() throws Exception;
    }
}
