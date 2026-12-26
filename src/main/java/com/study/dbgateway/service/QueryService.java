package com.study.dbgateway.service;

import com.study.dbgateway.config.GatewayProperties;
import com.study.dbgateway.config.GatewayProperties.DataSourceConfig;
import com.study.dbgateway.config.Permission;
import com.study.dbgateway.datasource.DataSourceManager;
import com.study.dbgateway.model.DataSourceInfo;
import com.study.dbgateway.model.QueryResult;
import com.study.dbgateway.model.TableDetail;
import com.study.dbgateway.model.TableInfo;
import com.study.dbgateway.model.UpdateResult;
import com.study.dbgateway.security.SqlGuard;
import com.study.dbgateway.security.SqlRejectedException;
import org.springframework.stereotype.Service;

import java.sql.Blob;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据库访问服务
 */
@Service
public class QueryService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final GatewayProperties properties;

    private final DataSourceManager dataSourceManager;

    private final SqlGuard sqlGuard;

    public QueryService(GatewayProperties properties, DataSourceManager dataSourceManager, SqlGuard sqlGuard) {
        this.properties = properties;
        this.dataSourceManager = dataSourceManager;
        this.sqlGuard = sqlGuard;
    }

    public List<DataSourceInfo> listDataSources() {
        List<DataSourceInfo> result = new ArrayList<>();
        properties.getDatasources().forEach((name, config) -> result.add(new DataSourceInfo(
                name, config.getDescription(), config.getPermission(),
                properties.maxRows(config), properties.queryTimeoutSeconds(config))));
        return result;
    }

    /**
     * 执行只读 SQL
     */
    public QueryResult query(String datasource, String sql) throws SQLException {
        DataSourceConfig config = dataSourceManager.getConfig(datasource);
        sqlGuard.checkQuery(sql);
        int maxRows = properties.maxRows(config);
        long start = System.currentTimeMillis();

        try (Connection conn = dataSourceManager.getConnection(datasource)) {
            // 只读连接，MySQL 会在会话级别设置 READ ONLY，作为 SQL 校验之外的兜底
            conn.setReadOnly(true);
            try (Statement stmt = conn.createStatement()) {
                // 多取一行，用于判断是否被截断
                stmt.setMaxRows(maxRows + 1);
                stmt.setQueryTimeout(properties.queryTimeoutSeconds(config));
                try (ResultSet rs = stmt.executeQuery(sql)) {
                    ResultSetMetaData metaData = rs.getMetaData();
                    int columnCount = metaData.getColumnCount();
                    List<String> columns = new ArrayList<>(columnCount);
                    for (int i = 1; i <= columnCount; i++) {
                        columns.add(metaData.getColumnLabel(i));
                    }

                    List<List<Object>> rows = new ArrayList<>();
                    boolean truncated = false;
                    while (rs.next()) {
                        if (rows.size() == maxRows) {
                            truncated = true;
                            break;
                        }
                        List<Object> row = new ArrayList<>(columnCount);
                        for (int i = 1; i <= columnCount; i++) {
                            row.add(convertValue(rs.getObject(i)));
                        }
                        rows.add(row);
                    }

                    String message = truncated
                            ? "结果超过 " + maxRows + " 行，已截断，请增加 WHERE 条件或使用 LIMIT 缩小范围"
                            : null;
                    return new QueryResult(columns, rows, rows.size(), truncated, System.currentTimeMillis() - start, message);
                }
            }
        }
    }

    /**
     * 执行写 SQL，仅 READ_WRITE 数据源可用
     */
    public UpdateResult update(String datasource, String sql) throws SQLException {
        DataSourceConfig config = dataSourceManager.getConfig(datasource);
        if (config.getPermission() != Permission.READ_WRITE) {
            throw new SqlRejectedException("数据源 " + datasource + " 为只读权限，不允许执行写操作");
        }
        sqlGuard.checkUpdate(sql);
        long start = System.currentTimeMillis();

        try (Connection conn = dataSourceManager.getConnection(datasource)) {
            conn.setReadOnly(false);
            try (Statement stmt = conn.createStatement()) {
                stmt.setQueryTimeout(properties.queryTimeoutSeconds(config));
                int affectedRows = stmt.executeUpdate(sql);
                return new UpdateResult(affectedRows, System.currentTimeMillis() - start);
            }
        }
    }

    /**
     * 列出当前库的表和视图
     */
    public List<TableInfo> listTables(String datasource) throws SQLException {
        try (Connection conn = dataSourceManager.getConnection(datasource);
             ResultSet rs = conn.getMetaData().getTables(conn.getCatalog(), null, "%", new String[]{"TABLE", "VIEW"})) {
            List<TableInfo> tables = new ArrayList<>();
            while (rs.next()) {
                tables.add(new TableInfo(rs.getString("TABLE_NAME"), rs.getString("TABLE_TYPE"), rs.getString("REMARKS")));
            }
            return tables;
        }
    }

    /**
     * 查看表的字段和索引
     */
    public TableDetail describeTable(String datasource, String table) throws SQLException {
        try (Connection conn = dataSourceManager.getConnection(datasource)) {
            DatabaseMetaData metaData = conn.getMetaData();
            String catalog = conn.getCatalog();

            List<TableDetail.Column> columns = new ArrayList<>();
            try (ResultSet rs = metaData.getColumns(catalog, null, table, "%")) {
                while (rs.next()) {
                    // 表名参数是模糊匹配（"_" 可匹配任意字符），这里过滤出完全一致的表
                    if (!table.equalsIgnoreCase(rs.getString("TABLE_NAME"))) {
                        continue;
                    }
                    columns.add(new TableDetail.Column(
                            rs.getString("COLUMN_NAME"),
                            columnType(rs),
                            "YES".equals(rs.getString("IS_NULLABLE")),
                            rs.getString("COLUMN_DEF"),
                            rs.getString("REMARKS"),
                            "YES".equals(rs.getString("IS_AUTOINCREMENT"))));
                }
            }
            if (columns.isEmpty()) {
                throw new IllegalArgumentException("表不存在：" + table);
            }

            // 按索引名分组，JDBC 按 INDEX_NAME、ORDINAL_POSITION 排序返回
            Map<String, TableDetail.Index> indexes = new LinkedHashMap<>();
            try (ResultSet rs = metaData.getIndexInfo(catalog, null, table, false, true)) {
                while (rs.next()) {
                    String indexName = rs.getString("INDEX_NAME");
                    if (indexName == null) {
                        continue;
                    }
                    boolean unique = !rs.getBoolean("NON_UNIQUE");
                    indexes.computeIfAbsent(indexName, name -> new TableDetail.Index(name, unique, new ArrayList<>()))
                            .columns().add(rs.getString("COLUMN_NAME"));
                }
            }
            return new TableDetail(table, columns, new ArrayList<>(indexes.values()));
        }
    }

    /**
     * 拼接字段类型，如 VARCHAR(64)、DECIMAL(10,2)
     */
    private String columnType(ResultSet rs) throws SQLException {
        String typeName = rs.getString("TYPE_NAME");
        int size = rs.getInt("COLUMN_SIZE");
        int digits = rs.getInt("DECIMAL_DIGITS");
        String upper = typeName.toUpperCase();
        if (upper.contains("CHAR")) {
            return typeName + "(" + size + ")";
        }
        if (upper.startsWith("DECIMAL") || upper.startsWith("NUMERIC")) {
            return typeName + "(" + size + "," + digits + ")";
        }
        return typeName;
    }

    /**
     * 将 JDBC 返回值转换为便于 JSON 输出的值
     */
    private Object convertValue(Object value) throws SQLException {
        if (value == null || value instanceof Number || value instanceof Boolean || value instanceof String) {
            return value;
        }
        if (value instanceof byte[] bytes) {
            return "<BLOB " + bytes.length + " bytes>";
        }
        if (value instanceof Blob blob) {
            return "<BLOB " + blob.length() + " bytes>";
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME);
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        // java.sql.Date、java.sql.Time、LocalDate 等直接使用 toString
        return value.toString();
    }
}
