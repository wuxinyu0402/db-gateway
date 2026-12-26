package com.study.dbgateway.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 审计日志：每次工具调用记录一行 JSON 到 logs/audit.log（不记录查询结果数据）
 */
@Component
public class AuditLogger {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    public static final String SUCCESS = "SUCCESS";

    public static final String BLOCKED = "BLOCKED";

    public static final String ERROR = "ERROR";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * @param tool       工具名
     * @param datasource 数据源
     * @param sql        SQL 或操作对象（如表名）
     * @param status     SUCCESS / BLOCKED / ERROR
     * @param reason     拦截或失败原因
     * @param rows       返回行数或影响行数
     * @param elapsedMs  耗时（毫秒）
     */
    public void log(String tool, String datasource, String sql, String status, String reason, Integer rows, long elapsedMs) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("tool", tool);
        entry.put("datasource", datasource);
        entry.put("sql", sql);
        entry.put("status", status);
        entry.put("reason", reason);
        entry.put("rows", rows);
        entry.put("elapsedMs", elapsedMs);
        try {
            AUDIT.info(objectMapper.writeValueAsString(entry));
        } catch (JsonProcessingException e) {
            AUDIT.info(entry.toString());
        }
    }
}
