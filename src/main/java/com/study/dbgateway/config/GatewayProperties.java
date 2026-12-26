package com.study.dbgateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 网关配置，对应配置前缀 gateway
 */
@ConfigurationProperties(prefix = "gateway")
public class GatewayProperties {

    /** 全局默认值 */
    private Defaults defaults = new Defaults();

    /** 数据源配置，key 为数据源名称 */
    private Map<String, DataSourceConfig> datasources = new LinkedHashMap<>();

    /**
     * 获取数据源实际生效的最大返回行数
     */
    public int maxRows(DataSourceConfig config) {
        return config.getMaxRows() != null ? config.getMaxRows() : defaults.getMaxRows();
    }

    /**
     * 获取数据源实际生效的查询超时（秒）
     */
    public int queryTimeoutSeconds(DataSourceConfig config) {
        return config.getQueryTimeoutSeconds() != null ? config.getQueryTimeoutSeconds() : defaults.getQueryTimeoutSeconds();
    }

    public Defaults getDefaults() {
        return defaults;
    }

    public void setDefaults(Defaults defaults) {
        this.defaults = defaults;
    }

    public Map<String, DataSourceConfig> getDatasources() {
        return datasources;
    }

    public void setDatasources(Map<String, DataSourceConfig> datasources) {
        this.datasources = datasources;
    }

    public static class Defaults {

        private int maxRows = 200;

        private int queryTimeoutSeconds = 30;

        public int getMaxRows() {
            return maxRows;
        }

        public void setMaxRows(int maxRows) {
            this.maxRows = maxRows;
        }

        public int getQueryTimeoutSeconds() {
            return queryTimeoutSeconds;
        }

        public void setQueryTimeoutSeconds(int queryTimeoutSeconds) {
            this.queryTimeoutSeconds = queryTimeoutSeconds;
        }
    }

    public static class DataSourceConfig {

        /** 数据源描述，会展示给 AI */
        private String description;

        private String url;

        private String username;

        private String password;

        /** 权限，默认只读 */
        private Permission permission = Permission.READ_ONLY;

        /** 最大返回行数，为空时使用全局默认值 */
        private Integer maxRows;

        /** 查询超时（秒），为空时使用全局默认值 */
        private Integer queryTimeoutSeconds;

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public Permission getPermission() {
            return permission;
        }

        public void setPermission(Permission permission) {
            this.permission = permission;
        }

        public Integer getMaxRows() {
            return maxRows;
        }

        public void setMaxRows(Integer maxRows) {
            this.maxRows = maxRows;
        }

        public Integer getQueryTimeoutSeconds() {
            return queryTimeoutSeconds;
        }

        public void setQueryTimeoutSeconds(Integer queryTimeoutSeconds) {
            this.queryTimeoutSeconds = queryTimeoutSeconds;
        }
    }
}
