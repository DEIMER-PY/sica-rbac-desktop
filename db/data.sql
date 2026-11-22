-- =====================================================================
-- SICA - data.sql : datos iniciales y de demostración
-- Credenciales demo (ver README):
--   admin@acme.com        / Admin2026*   (Superusuario)
--   supervisor@acme.com   / Super2026*   (Supervisor de Seguridad)
--   guarda@acme.com       / Guarda2026*  (Guarda de Seguridad)
--   funcionario@acme.com  / Func2026*    (Funcionario de Empresa - NovaTech)
--   funcionaria2@acme.com / Func2026*    (Funcionario de Empresa - Andina Data)
--   kiosco@acme.com       / Kiosco2026*  (Kiosco de Autoservicio: identidad del portal móvil)
-- =====================================================================
USE sica;
-- Las fechas de ejemplo se calculan en hora de Colombia (el contenedor suele estar en UTC).
SET time_zone = '-05:00';

-- ---------- Roles ----------
INSERT INTO roles (id, nombre_rol) VALUES
    (1, 'Superusuario'),
    (2, 'Supervisor de Seguridad'),
    (3, 'Guarda de Seguridad'),
    (4, 'Funcionario de Empresa'),
    (5, 'Kiosco de Autoservicio');

-- ---------- Permisos granulares ----------
INSERT INTO permisos (id, nombre_permiso, descripcion) VALUES
    (1,  'ver_usuarios',          'Consultar usuarios del sistema'),
    (2,  'crear_usuario',         'Crear usuarios'),
    (3,  'editar_usuario',        'Actualizar usuarios'),
    (4,  'eliminar_usuario',      'Eliminar o desactivar usuarios'),
    (5,  'gestionar_roles',       'Asignar permisos a roles'),
    (6,  'ver_empresas',          'Consultar empresas'),
    (7,  'crear_empresa',         'Crear empresas'),
    (8,  'editar_empresa',        'Actualizar empresas'),
    (9,  'eliminar_empresa',      'Eliminar empresas'),
    (10, 'ver_personas',          'Consultar personas'),
    (11, 'crear_persona',         'Registrar personas (trabajadores e invitados)'),
    (12, 'editar_persona',        'Actualizar personas'),
    (13, 'eliminar_persona',      'Eliminar personas'),
    (14, 'bloquear_persona',      'Cambiar el estado de acceso de una persona'),
    (15, 'ver_visitas',           'Consultar visitas'),
    (16, 'registrar_visita',      'Registrar ingresos en portería (check-in)'),
    (17, 'pre_registrar_visita',  'Pre-registrar invitados'),
    (18, 'aprobar_visita',        'Aprobar o rechazar ingresos pendientes'),
    (19, 'registrar_salida',      'Registrar salidas (check-out)'),
    (20, 'registrar_incidente',   'Registrar incidentes de seguridad'),
    (21, 'ver_incidentes',        'Consultar incidentes'),
    (22, 'generar_reporte',       'Generar reportes operativos'),
    (23, 'generar_reporte_auditoria', 'Consultar y exportar la bitácora de auditoría'),
    (24, 'modo_evacuacion',       'Ver el listado de personas dentro del complejo');

-- ---------- Matriz rol-permisos ----------
-- Superusuario: todos
INSERT INTO rol_permisos (rol_id, permiso_id) SELECT 1, id FROM permisos;

-- Supervisor de Seguridad
INSERT INTO rol_permisos (rol_id, permiso_id) SELECT 2, id FROM permisos WHERE nombre_permiso IN (
    'ver_empresas', 'ver_personas', 'crear_persona', 'editar_persona', 'bloquear_persona',
    'ver_visitas', 'registrar_visita', 'registrar_salida', 'registrar_incidente', 'ver_incidentes',
    'generar_reporte', 'generar_reporte_auditoria', 'modo_evacuacion');

-- Guarda de Seguridad
INSERT INTO rol_permisos (rol_id, permiso_id) SELECT 3, id FROM permisos WHERE nombre_permiso IN (
    'ver_empresas', 'ver_personas', 'crear_persona', 'ver_visitas', 'registrar_visita',
    'registrar_salida', 'modo_evacuacion');

-- Funcionario de Empresa
INSERT INTO rol_permisos (rol_id, permiso_id) SELECT 4, id FROM permisos WHERE nombre_permiso IN (
    'ver_empresas', 'ver_personas', 'crear_persona', 'ver_visitas', 'pre_registrar_visita', 'aprobar_visita');

-- [EXT] Kiosco de Autoservicio (portal móvil): mínimo privilegio, solo puede crear solicitudes de ingreso
INSERT INTO rol_permisos (rol_id, permiso_id) SELECT 5, id FROM permisos WHERE nombre_permiso IN (
    'ver_empresas', 'ver_personas', 'crear_persona', 'ver_visitas', 'registrar_visita');

-- ---------- Estados ----------
INSERT INTO persona_estados_acceso (id, nombre_estado) VALUES
    (1, 'Activo'),
    (2, 'Con Prohibicion de Ingreso');

-- [NORM] Catálogo de tipos de persona (antes ENUM)
INSERT INTO tipos_persona (id, nombre_tipo) VALUES
    (1, 'Trabajador'),
    (2, 'Invitado');

INSERT INTO visita_estados (id, nombre_estado) VALUES
    (1, 'Pendiente de Aprobacion'),
    (2, 'Pendiente de Aprobacion por Olvido'),
    (3, 'Aprobado'),
    (4, 'Rechazado'),
    (5, 'Dentro'),
    (6, 'Fuera'),
    (7, 'Cerrada por Sistema (Salida Olvidada)'),
    (8, 'Expirado');

-- ---------- Empresas ----------
INSERT INTO empresas (id, nombre, contacto_principal) VALUES
    (1, 'NovaTech Solutions', 'Laura Gómez'),
    (2, 'Andina Data S.A.S.', 'Carlos Pérez'),
    (3, 'Caribe Logistics', 'María Torres'),
    (4, 'BioAcme Labs', 'Andrés Rojas'),
    (5, 'Quantum Legal', 'Paula Méndez');

-- ---------- Usuarios (password = BCrypt) ----------
INSERT INTO usuarios (id, nombre, email, password, rol_id, esta_activo) VALUES
    (1, 'Administrador SICA',  'admin@acme.com',        '$2a$10$wPhzSRrGBC.Yrwn0CP.65.NnNw9Ssq8zRZJq5/RS08n2nnkzbFycu', 1, TRUE),
    (2, 'Sofía Supervisora',   'supervisor@acme.com',   '$2a$10$qA.YiSPi.s5r6xddsQ7kD.iOkWOnXR0FCDRpPxfC.iAc/RwENXnJu', 2, TRUE),
    (3, 'Gabriel Guarda',      'guarda@acme.com',       '$2a$10$t/9Y00m0zRffS7Tmm3TD.u6jysR/wmiX6jgMyjjw7oNbSafaZw.pG', 3, TRUE),
    (4, 'Laura Gómez',         'funcionario@acme.com',  '$2a$10$4RFdoVmSwnScvpj9WH44g.db39QyE/45jrwcGzoPwCrBfrPIC7YD.', 4, TRUE),
    (5, 'Carlos Pérez',        'funcionaria2@acme.com', '$2a$10$4RFdoVmSwnScvpj9WH44g.db39QyE/45jrwcGzoPwCrBfrPIC7YD.', 4, TRUE),
    (6, 'Usuario Inactivo',    'inactivo@acme.com',     '$2a$10$t/9Y00m0zRffS7Tmm3TD.u6jysR/wmiX6jgMyjjw7oNbSafaZw.pG', 3, FALSE),
    (7, 'Kiosco Móvil',        'kiosco@acme.com',       '$2a$10$sqEp4ADYR1GZjG74AFQb0OsgMW/q6SktZdYMgHOy.7u6rgUJkTk5C', 5, TRUE);

-- [NORM] Especialización: empresa de cada Funcionario de Empresa
INSERT INTO funcionarios_empresa (usuario_id, empresa_id) VALUES
    (4, 1),
    (5, 2);

-- ---------- Personas ----------
INSERT INTO personas (id, nombre, documento_identidad, empresa_id, tipo_persona_id, estado_acceso_id, url_foto) VALUES
    (1, 'Ana Martínez',     '1001001001', 1, 1, 1, 'https://randomuser.me/api/portraits/women/44.jpg'),
    (2, 'Jorge Ramírez',    '1001001002', 1, 1, 1, 'https://randomuser.me/api/portraits/men/32.jpg'),
    (3, 'Valentina Ruiz',   '1001001003', 2, 1, 1, 'https://randomuser.me/api/portraits/women/68.jpg'),
    (4, 'Pedro Castillo',   '1001001004', 3, 1, 1, 'https://randomuser.me/api/portraits/men/75.jpg'),
    (5, 'Camila Herrera',   '2002002001', 1, 2, 1, 'https://randomuser.me/api/portraits/women/12.jpg'),
    (6, 'Ricardo Salas',    '2002002002', 2, 2, 1, 'https://randomuser.me/api/portraits/men/41.jpg'),
    (7, 'Mateo Bloqueado',  '3003003001', NULL, 2, 2, 'https://randomuser.me/api/portraits/men/90.jpg'),
    (8, 'Lucía Fernández',  '1001001005', 4, 1, 1, 'https://randomuser.me/api/portraits/women/21.jpg');

-- ---------- Visitas de ejemplo (fechas relativas para que la demo funcione cualquier día) ----------
INSERT INTO visitas (id, persona_id, fecha_entrada, fecha_salida, estado_visita_id, vehiculo_placa,
                     visita_aprobada_por, empresa_destino_id, fecha_programada, motivo, codigo_pase, creado_por) VALUES
    -- Pre-registrada y aprobada para hoy (Flujo 1)
    (1, 5, NULL, NULL, 3, NULL, 4, 1, DATE_ADD(CURDATE(), INTERVAL 10 HOUR), 'Reunión comercial', 'PASE-0001', 4),
    -- Trabajador que salió ayer sin registrar la salida (Flujo 4: queda 'Dentro')
    (2, 2, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 1 DAY), NULL, 5, 'ABC123', NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    -- Visitas históricas cerradas correctamente
    (3, 1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 1 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 1 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (4, 3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 2 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 18 HOUR), INTERVAL 2 DAY), 6, 'XYZ789', NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (5, 6, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 11 HOUR), INTERVAL 2 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 12 HOUR), INTERVAL 2 DAY), 6, NULL, 5, 2, NULL, 'Entrevista', NULL, 3),
    -- Trabajadora dentro del complejo ahora mismo
    (6, 8, DATE_ADD(CURDATE(), INTERVAL 7 HOUR), NULL, 5, NULL, NULL, 4, NULL, 'Jornada laboral', NULL, 3);

-- Historial de dos semanas para los indicadores y mini gráficos de Inicio (todas cerradas: no alteran los flujos)
INSERT INTO visitas (persona_id, fecha_entrada, fecha_salida, estado_visita_id, vehiculo_placa,
                     visita_aprobada_por, empresa_destino_id, fecha_programada, motivo, codigo_pase, creado_por) VALUES
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 13 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 13 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 13 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 13 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 12 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 12 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 12 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 12 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 12 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 18 HOUR), INTERVAL 12 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 11 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 11 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 11 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 11 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 10 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 10 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 9 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 9 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 9 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 9 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 9 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 18 HOUR), INTERVAL 9 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 8 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 8 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 8 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 8 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 7 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 7 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 6 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 6 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 6 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 6 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 6 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 18 HOUR), INTERVAL 6 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 5 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 5 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 5 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 5 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 5 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 18 HOUR), INTERVAL 5 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 4 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 4 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 4 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 4 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 3 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 3 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (3, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 3 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 17 HOUR), INTERVAL 3 DAY), 6, NULL, NULL, 2, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 3 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 18 HOUR), INTERVAL 3 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 1 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 1 DAY), 6, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3),
    (1, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 7 HOUR), INTERVAL 2 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 2 DAY), 6, NULL, NULL, 1, NULL, 'Jornada laboral', NULL, 3),
    (5, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 10 HOUR), INTERVAL 5 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 12 HOUR), INTERVAL 5 DAY), 6, NULL, 4, 1, NULL, 'Reunión de seguimiento', NULL, 3),
    (6, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 15 HOUR), INTERVAL 4 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 16 HOUR), INTERVAL 4 DAY), 6, 'JKL456', 5, 2, NULL, 'Entrega de equipos', NULL, 3),
    (5, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 9 HOUR), INTERVAL 3 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 11 HOUR), INTERVAL 3 DAY), 6, NULL, 4, 1, NULL, 'Capacitación', NULL, 3),
    (6, NULL, NULL, 4, NULL, 5, 2, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 14 HOUR), INTERVAL 6 DAY), 'Visita sin cita', NULL, 3),
    (4, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 8 HOUR), INTERVAL 4 DAY), DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 0 HOUR), INTERVAL 3 DAY), 7, NULL, NULL, 3, NULL, 'Jornada laboral', NULL, 3);

INSERT INTO incidentes (visita_id, reportado_por_id, fecha, descripcion) VALUES
    (5, 2, DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 11 HOUR), INTERVAL 2 DAY), 'Invitado intentó acceder a un piso no autorizado. Se le acompañó a recepción.');

INSERT INTO bitacora_auditoria (usuario_id, accion_realizada, tabla_afectada, registro_id_afectado, detalles) VALUES
    (1, 'CARGA_INICIAL', NULL, NULL, '{"origen":"data.sql"}');
