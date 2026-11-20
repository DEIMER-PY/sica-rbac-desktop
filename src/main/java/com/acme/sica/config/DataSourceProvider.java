package com.acme.sica.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;

/**
 * Patrón Singleton (inicialización perezosa thread-safe, idiom "holder").
 * Garantiza un único pool de conexiones HikariCP compartido por toda la aplicación.
 */
public final class DataSourceProvider {

    private DataSourceProvider() {
    }

    private static final class Holder {
        private static final HikariDataSource INSTANCE = create();

        private static HikariDataSource create() {
            AppConfig cfg = AppConfig.get();
            HikariConfig hc = new HikariConfig();
            hc.setJdbcUrl(cfg.value("sica.db.url"));
            hc.setUsername(cfg.value("sica.db.user"));
            hc.setPassword(cfg.value("sica.db.password"));
            hc.setMaximumPoolSize(cfg.intValue("sica.db.pool.size", 10));
            hc.setPoolName("sica-pool");
            hc.setConnectionTimeout(8_000);
            hc.addDataSourceProperty("cachePrepStmts", "true");
            hc.addDataSourceProperty("prepStmtCacheSize", "250");
            return new HikariDataSource(hc);
        }
    }

    public static DataSource get() {
        return Holder.INSTANCE;
    }

    public static void shutdown() {
        Holder.INSTANCE.close();
    }
}
