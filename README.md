# db-gateway

让 AI 通过 MCP（stdio）安全访问数据库的本地中间件。

- AI 只能看到**数据源名称和描述**，看不到 IP、账号、密码
- 每个数据源单独配置权限，**默认只读**
- 所有调用写入审计日志

## 技术栈

JDK 21、Spring Boot 3.5、Spring AI MCP Server（stdio）、HikariCP、JSqlParser、MySQL Connector/J

## 快速开始

### 1. 配置数据源

```bash
cp config/datasources.example.yml config/datasources.yml
```

编辑 `config/datasources.yml`，填入真实连接信息。该文件已加入 `.gitignore`，**不会被提交**。

> URL 中必须带库名（如 `jdbc:mysql://127.0.0.1:3306/order_db`），`list_tables` / `describe_table` 基于当前库工作。
> 强烈建议数据库端使用**只有 SELECT 权限**的账号，这是最可靠的一层防护。

### 2. 打包

```bash
mvn clean package
```

产物：`target/db-gateway.jar`

### 3. 在 AI 客户端中配置 MCP

stdio 模式下程序由 AI 客户端拉起，工作目录不确定，因此需要通过 `DB_GATEWAY_HOME` 指定项目目录（程序从 `${DB_GATEWAY_HOME}/config/datasources.yml` 读配置，往 `${DB_GATEWAY_HOME}/logs/` 写日志）。

Antigravity / Cursor / Claude Desktop 等客户端的 MCP 配置格式基本一致：

```json
{
  "mcpServers": {
    "db-gateway": {
      "command": "C:/Program Files/Java/jdk-21.0.12/bin/java.exe",
      "args": [
        "-DDB_GATEWAY_HOME=D:/study/code/db-gateway",
        "-jar",
        "D:/study/code/db-gateway/target/db-gateway.jar"
      ]
    }
  }
}
```

如需把敏感配置放到其他位置（例如 AI Agent 工作区之外），追加启动参数：

```
--spring.config.additional-location=file:C:/Users/xxx/.db-gateway/datasources.yml
```

## MCP 工具

| 工具 | 说明 |
|------|------|
| `list_datasources` | 列出数据源名称、描述、权限、最大行数、超时 |
| `list_tables` | 列出表和视图及注释 |
| `describe_table` | 查看字段、类型、可空、默认值、注释、自增、索引 |
| `execute_query` | 执行只读 SQL：SELECT / SHOW / DESC / EXPLAIN |
| `execute_update` | 执行写 SQL：INSERT / UPDATE / DELETE，仅 `READ_WRITE` 数据源可用 |

建议在客户端中将 `execute_update` 设置为“每次调用需人工确认”。

查询结果格式：

```json
{"columns":["id","name"],"rows":[[1,"a"],[2,"b"]],"rowCount":2,"truncated":false,"elapsedMs":12}
```

## 安全规则

| 场景 | 处理 |
|------|------|
| SQL 解析失败 / 多条语句 | 拒绝 |
| MySQL 可执行注释 `/*! ... */` | 拒绝 |
| `execute_query` | 只允许 SELECT / SHOW / DESC / EXPLAIN；禁止 `INTO`（含 OUTFILE）、`FOR UPDATE`、`FOR SHARE`、`LOCK IN SHARE MODE`、`EXPLAIN ANALYZE`、`LOAD_FILE` |
| `execute_update` | 只允许 INSERT / UPDATE / DELETE；UPDATE / DELETE 必须带 WHERE；数据源必须为 `READ_WRITE` |
| DDL、GRANT、SET、CALL、LOAD DATA、USE 等 | 一律拒绝 |

其他兜底措施：

- 查询使用只读连接（`Connection.setReadOnly(true)`，MySQL 会话级 READ ONLY）
- MySQL 连接强制 `allowMultiQueries=false`、`allowLoadLocalInfile=false`，URL 中配置为 true 会直接报错
- 最大返回行数默认 200、查询超时默认 30 秒，可按数据源覆盖；超出行数时截断并提示 AI

> 关键字类规则直接匹配原始 SQL，字符串或注释中出现这些关键字也会被拦截（宁可误拦）。

## 日志

| 文件 | 内容 |
|------|------|
| `logs/app.log` | 程序运行日志 |
| `logs/audit.log` | 审计日志，每次工具调用一行 JSON：工具、数据源、SQL、状态（SUCCESS/BLOCKED/ERROR）、原因、行数、耗时 |

按天滚动，保留 30 天，不记录查询结果数据。

> stdio 模式下 stdout 是 MCP 通信通道，程序已关闭 Banner 和所有控制台日志，**不要**在代码中使用 `System.out`。

## 注意事项

- 能读本机文件的 AI Agent 仍然可以直接读取 `config/datasources.yml`，如需更高安全性，请将其移到 Agent 工作区之外并用 `--spring.config.additional-location` 指定。
- 某个数据源连不上（如未开 VPN）不影响服务启动，只在调用该数据源时报错。
