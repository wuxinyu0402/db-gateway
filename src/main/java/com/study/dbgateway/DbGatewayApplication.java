package com.study.dbgateway;

import com.study.dbgateway.config.GatewayProperties;
import com.study.dbgateway.tool.DbTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 数据源由 DataSourceManager 自行管理，排除 Spring Boot 默认的单数据源自动配置
 */
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
@EnableConfigurationProperties(GatewayProperties.class)
public class DbGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(DbGatewayApplication.class, args);
    }

    /**
     * 将 DbTools 中的 @Tool 方法注册为 MCP 工具
     */
    @Bean
    public ToolCallbackProvider dbToolCallbacks(DbTools dbTools) {
        return MethodToolCallbackProvider.builder().toolObjects(dbTools).build();
    }
}
