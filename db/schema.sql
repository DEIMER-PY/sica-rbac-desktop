-- =====================================================================
-- SICA - Sistema Integrado de Control de Acceso (Zona Acme)
-- schema.sql : creación de la base de datos
-- Basado en el modelo oficial del enunciado, normalizado hasta 4FN.
-- [EXT]  = extensión mínima justificada en el README.
-- [NORM] = cambio de normalización documentado en docs/base-de-datos.md.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS sica CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE sica;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS bitacora_auditoria, incidentes, visitas, personas, funcionarios_empresa, usuarios,
    rol_permisos, permisos, roles, visita_estados, persona_estados_acceso, tipos_persona, empresas;
SET FOREIGN_KEY_CHECKS = 1;

-- =========== TABLAS DE AUTENTICACIÓN Y AUTORIZACIÓN (RBAC) ===========

CREATE TABLE roles (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_rol VARCHAR(50) UNIQUE NOT NULL
) ENGINE = InnoDB;

CREATE TABLE permisos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_permiso VARCHAR(100) UNIQUE NOT NULL,
    descripcion TEXT
) ENGINE = InnoDB;

CREATE TABLE rol_permisos (
    rol_id INT,
    permiso_id INT,
    PRIMARY KEY (rol_id, permiso_id),
    FOREIGN KEY (rol_id) REFERENCES roles (id) ON DELETE CASCADE,
    FOREIGN KEY (permiso_id) REFERENCES permisos (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- =========== TABLAS DE CONSULTA (LOOKUP TABLES) PARA ESTADOS ===========

CREATE TABLE persona_estados_acceso (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_estado VARCHAR(50) UNIQUE NOT NULL
) ENGINE = InnoDB;

CREATE TABLE visita_estados (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_estado VARCHAR(50) UNIQUE NOT NULL
) ENGINE = InnoDB;

-- [NORM] El ENUM('Trabajador','Invitado') pasa a catálogo, igual que los demás estados:
-- el dominio vive en los datos (se amplía con un INSERT, sin ALTER TABLE) y se referencia por FK.
CREATE TABLE tipos_persona (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_tipo VARCHAR(30) UNIQUE NOT NULL
) ENGINE = InnoDB;

-- =========== TABLAS OPERACIONALES DEL NEGOCIO ===========

CREATE TABLE empresas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    contacto_principal VARCHAR(100)
) ENGINE = InnoDB;

-- Se crea después de empresas por la FK [EXT] empresa_id
CREATE TABLE usuarios (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,              -- hash BCrypt
    rol_id INT NOT NULL,
    esta_activo BOOLEAN NOT NULL DEFAULT TRUE,
    FOREIGN KEY (rol_id) REFERENCES roles (id) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE = InnoDB;

-- [NORM] Especialización 1:1 de usuarios. La empresa solo tiene sentido para el rol "Funcionario de Empresa":
-- como columna de usuarios era nula para los demás roles y dependía del rol. Aquí cada fila es un hecho completo.
CREATE TABLE funcionarios_empresa (
    usuario_id INT PRIMARY KEY,
    empresa_id INT NOT NULL,
    FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (empresa_id) REFERENCES empresas (id) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE personas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    documento_identidad VARCHAR(20) UNIQUE NOT NULL,
    empresa_id INT,
    tipo_persona_id INT NOT NULL,                -- [NORM] antes ENUM tipo_persona
    estado_acceso_id INT NOT NULL DEFAULT 1,
    url_foto VARCHAR(255),
    FOREIGN KEY (empresa_id) REFERENCES empresas (id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (tipo_persona_id) REFERENCES tipos_persona (id) ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (estado_acceso_id) REFERENCES persona_estados_acceso (id) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE visitas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    persona_id INT NOT NULL,                     -- [NORM] toda visita es de una persona (1,1)
    fecha_entrada DATETIME,
    fecha_salida DATETIME,
    estado_visita_id INT NOT NULL,               -- [NORM] toda visita tiene estado (1,1)
    vehiculo_placa VARCHAR(10),
    visita_aprobada_por INT,
    empresa_destino_id INT NULL,                 -- [EXT] empresa visitada (enruta la solicitud)
    fecha_programada DATETIME NULL,              -- [EXT] fecha/hora del pre-registro
    motivo VARCHAR(255) NULL,                    -- [EXT] motivo de la visita
    codigo_pase VARCHAR(12) NULL UNIQUE,         -- [EXT] código del pase (QR / consulta móvil)
    creado_por INT NULL,                         -- [EXT] usuario que creó el registro
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP, -- [EXT]
    CONSTRAINT chk_visita_salida_posterior CHECK (fecha_salida IS NULL OR fecha_entrada IS NULL OR fecha_salida >= fecha_entrada),
    FOREIGN KEY (persona_id) REFERENCES personas (id),
    FOREIGN KEY (estado_visita_id) REFERENCES visita_estados (id),
    FOREIGN KEY (visita_aprobada_por) REFERENCES usuarios (id),
    FOREIGN KEY (empresa_destino_id) REFERENCES empresas (id),
    FOREIGN KEY (creado_por) REFERENCES usuarios (id)
) ENGINE = InnoDB;

CREATE TABLE incidentes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    visita_id INT,
    reportado_por_id INT NOT NULL,               -- [NORM] todo incidente tiene autor (1,1)
    fecha DATETIME NOT NULL,
    descripcion TEXT NOT NULL,
    FOREIGN KEY (visita_id) REFERENCES visitas (id),
    FOREIGN KEY (reportado_por_id) REFERENCES usuarios (id)
) ENGINE = InnoDB;

-- =========== TABLA DE AUDITORÍA ===========

CREATE TABLE bitacora_auditoria (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT,
    fecha_hora TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    accion_realizada VARCHAR(255) NOT NULL,
    tabla_afectada VARCHAR(100),
    registro_id_afectado INT,
    detalles TEXT,
    FOREIGN KEY (usuario_id) REFERENCES usuarios (id)
) ENGINE = InnoDB;

-- =========== ÍNDICES DE RENDIMIENTO ===========
CREATE INDEX idx_visitas_persona_estado ON visitas (persona_id, estado_visita_id);
CREATE INDEX idx_visitas_estado_empresa ON visitas (estado_visita_id, empresa_destino_id);
CREATE INDEX idx_bitacora_fecha ON bitacora_auditoria (fecha_hora);
CREATE INDEX idx_bitacora_accion ON bitacora_auditoria (accion_realizada);
CREATE INDEX idx_funcionarios_empresa ON funcionarios_empresa (empresa_id);

-- =========== INTEGRIDAD DE LA ESPECIALIZACIÓN ===========
-- Solo un usuario con rol "Funcionario de Empresa" puede quedar asociado a una empresa.
DELIMITER $$
CREATE TRIGGER trg_funcionario_rol_valido_ins
    BEFORE INSERT ON funcionarios_empresa
    FOR EACH ROW
BEGIN
    IF (SELECT r.nombre_rol FROM usuarios u JOIN roles r ON r.id = u.rol_id WHERE u.id = NEW.usuario_id)
        <> 'Funcionario de Empresa' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Solo un Funcionario de Empresa puede asociarse a una empresa';
    END IF;
END$$
DELIMITER ;

-- =========== INMUTABILIDAD DE LA BITÁCORA ===========
-- Cualquier intento de modificar o borrar un registro de auditoría es rechazado por el motor.
CREATE TRIGGER trg_bitacora_no_update
    BEFORE UPDATE ON bitacora_auditoria
    FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La bitacora de auditoria es inmutable: UPDATE no permitido';

CREATE TRIGGER trg_bitacora_no_delete
    BEFORE DELETE ON bitacora_auditoria
    FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La bitacora de auditoria es inmutable: DELETE no permitido';
