package com.acme.sica.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;

/**
 * Configuración de la aplicación con precedencia:
 * variables de entorno &gt; config.local.properties (directorio de trabajo) &gt; application.properties (classpath).
 * <p>Una clave {@code sica.db.url} se mapea a la variable de entorno {@code SICA_DB_URL}.</p>
 */
public final class AppConfig {

    private static final AppConfig INSTANCE = new AppConfig();
    private final Properties props = new Properties();

    private AppConfig() {
        try (InputStream in = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (in != null) {
                props.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer application.properties", e);
        }
        Path local = Path.of("config.local.properties");
        if (Files.exists(local)) {
            try (Reader r = Files.newBufferedReader(local, StandardCharsets.UTF_8)) {
                props.load(r);
            } catch (IOException e) {
                throw new IllegalStateException("No se pudo leer config.local.properties", e);
            }
        }
    }

    public static AppConfig get() {
        return INSTANCE;
    }

    public String value(String key) {
        String envKey = key.toUpperCase().replace('.', '_');
        return Optional.ofNullable(System.getenv(envKey))
                .or(() -> Optional.ofNullable(System.getProperty(key)))
                .orElseGet(() -> props.getProperty(key));
    }

    public String value(String key, String defaultValue) {
        return Optional.ofNullable(value(key)).orElse(defaultValue);
    }

    public int intValue(String key, int defaultValue) {
        return Optional.ofNullable(value(key)).map(String::trim).map(Integer::parseInt).orElse(defaultValue);
    }

    public boolean boolValue(String key, boolean defaultValue) {
        return Optional.ofNullable(value(key)).map(String::trim).map(Boolean::parseBoolean).orElse(defaultValue);
    }
}
