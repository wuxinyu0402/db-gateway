package com.study.dbgateway.datasource;

import com.study.dbgateway.config.GatewayProperties;
import com.study.dbgateway.config.GatewayProperties.DataSourceConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据源管理：每个数据源一个小连接池，首次使用时才创建
 */
@Component
public class DataSourceManager implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(DataSourceManager.class);

    /** MySQL URL 中禁止开启的危险参数 */
    private static final List<String> FORBIDDEN_URL_PARAMS = List.of("allowmultiqueries=true", "allowloadlocalinfile=true");

    private final GatewayProperties properties;

    private final Map<String, HikariDataSource> pools = new ConcurrentHashMap<>();

    public DataSourceManager(GatewayProperties properties, @Value("${DB_GATEWAY_HOME:.}") String home) {
        this.properties = properties;
        if (properties.getDatasources().isEmpty()) {
            log.warn("未配置任何数据源，请检查配置文件：{}/config/datasources.yml", home);
        } else {
            log.info("已加载数据源：{}", properties.getDatasources().keySet());
        }
    }

    /**
     * 获取数据源配置，不存在时抛出异常
     */
    public DataSourceConfig getConfig(String name) {
        DataSourceConfig config = properties.getDatasources().get(name);
        if (config == null) {
            throw new IllegalArgumentException("数据源不存在：" + name + "，可用数据源：" + properties.getDatasources().keySet());
        }
        return config;
    }

    public Connection getConnection(String name) throws SQLException {
        DataSourceConfig config = getConfig(name);
        return pools.computeIfAbsent(name, key -> createPool(key, config)).getConnection();
    }

    private HikariDataSource createPool(String name, DataSourceConfig config) {
        String url = config.getUrl();
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName("gw-" + name);
        hikari.setJdbcUrl(url);
        hikari.setUsername(config.getUsername());
        hikari.setPassword(config.getPassword());
        // 只有本机 AI 使用，连接数取小值
        hikari.setMaximumPoolSize(3);
        hikari.setMinimumIdle(0);
        hikari.setConnectionTimeout(10_000);

        if (url != null && url.startsWith("jdbc:mysql:")) {
            String lowerUrl = url.toLowerCase();
            for (String param : FORBIDDEN_URL_PARAMS) {
                if (lowerUrl.contains(param)) {
                    throw new IllegalStateException("数据源 " + name + " 的 URL 禁止配置 " + param);
                }
            }
            // 兜底：禁止一次执行多条语句、禁止读取客户端本地文件
            hikari.addDataSourceProperty("allowMultiQueries", "false");
            hikari.addDataSourceProperty("allowLoadLocalInfile", "false");
            // 让 DatabaseMetaData 能返回表注释
            hikari.addDataSourceProperty("useInformationSchema", "true");
        }

        log.info("创建数据源连接池：{}", name);
        return new HikariDataSource(hikari);
    }

    @Override
    public void destroy() {
        pools.values().forEach(HikariDataSource::close);
    }
}
