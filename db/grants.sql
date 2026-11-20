-- =====================================================================
-- SICA - grants.sql : mínimo privilegio para el usuario de la aplicación
-- Defensa en profundidad: además de los triggers, el usuario de la app
-- solo puede LEER e INSERTAR en la bitácora (nunca UPDATE/DELETE).
-- Se ejecuta automáticamente con docker compose (03-grants.sql) o a mano
-- como root sobre cualquier MySQL 8 (p. ej. el contenedor del curso).
-- =====================================================================
CREATE USER IF NOT EXISTS 'sica_app'@'%' IDENTIFIED BY 'sica_app_change_me';

GRANT SELECT, INSERT, UPDATE, DELETE ON sica.roles                  TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON sica.permisos               TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON sica.rol_permisos           TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON sica.usuarios               TO 'sica_app'@'%';
GRANT SELECT                         ON sica.persona_estados_acceso TO 'sica_app'@'%';
GRANT SELECT                         ON sica.visita_estados         TO 'sica_app'@'%';
GRANT SELECT                         ON sica.tipos_persona          TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON sica.funcionarios_empresa   TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON sica.empresas               TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON sica.personas               TO 'sica_app'@'%';
GRANT SELECT, INSERT, UPDATE         ON sica.visitas                TO 'sica_app'@'%';
GRANT SELECT, INSERT                 ON sica.incidentes             TO 'sica_app'@'%';
GRANT SELECT, INSERT                 ON sica.bitacora_auditoria     TO 'sica_app'@'%';

FLUSH PRIVILEGES;
