# Base de datos de SICA: modelos, DER y normalización

Este documento describe la base de datos `sica` en sus tres niveles de abstracción y demuestra que el esquema está en
**cuarta forma normal (4FN)**. Los scripts están en [`db/`](../db): `schema.sql` (modelo físico), `data.sql` (datos de
demostración) y `grants.sql` (permisos del usuario de la aplicación).

| Nivel | Responde a | Sección | Diagrama |
|---|---|---|---|
| Conceptual | ¿Qué cosas existen en el negocio y cómo se relacionan? | [1](#1-modelo-conceptual) | [`diagramas/bd-conceptual.mmd`](diagramas/bd-conceptual.mmd) |
| Lógico | ¿Qué tablas, columnas, claves y relaciones las representan? | [2](#2-modelo-lógico-der) | [`diagramas/bd-logico.mmd`](diagramas/bd-logico.mmd) |
| Físico | ¿Cómo se almacenan en MySQL 8: tipos, índices, restricciones, triggers? | [3](#3-modelo-físico) | `db/schema.sql` |
| Normalización | ¿Por qué no hay redundancia ni anomalías? | [4](#4-normalización-hasta-4fn) | — |

Los diagramas están en Mermaid: GitHub los dibuja directamente y las fuentes de `docs/diagramas/` se pueden exportar a
imagen (PNG/SVG) para la entrega con [mermaid.live](https://mermaid.live) o con
`npx @mermaid-js/mermaid-cli -i docs/diagramas/bd-logico.mmd -o bd-logico.svg`.

---

## 1. Modelo conceptual

Es el nivel más abstracto: entidades del negocio y relaciones con su **cardinalidad (mínima, máxima)**, sin
detalles técnicos.

```mermaid
erDiagram
    ROL ||--o{ USUARIO : "tiene (1,1)-(0,N)"
    ROL }o--o{ PERMISO : "concede (N:M)"
    USUARIO ||--o| FUNCIONARIO_EMPRESA : "es (1,1)-(0,1)"
    EMPRESA ||--o{ FUNCIONARIO_EMPRESA : "emplea (1,1)-(0,N)"
    TIPO_PERSONA ||--o{ PERSONA : "clasifica (1,1)-(0,N)"
    ESTADO_ACCESO ||--o{ PERSONA : "restringe (1,1)-(0,N)"
    EMPRESA |o--o{ PERSONA : "vincula (0,1)-(0,N)"
    PERSONA ||--o{ VISITA : "realiza (1,1)-(0,N)"
    ESTADO_VISITA ||--o{ VISITA : "describe (1,1)-(0,N)"
    EMPRESA |o--o{ VISITA : "recibe (0,1)-(0,N)"
    USUARIO |o--o{ VISITA : "aprueba / registra (0,1)-(0,N)"
    VISITA |o--o{ INCIDENTE : "origina (0,1)-(0,N)"
    USUARIO ||--o{ INCIDENTE : "reporta (1,1)-(0,N)"
    USUARIO |o--o{ REGISTRO_AUDITORIA : "ejecuta (0,1)-(0,N)"
```

| Relación | Lectura | Cardinalidad |
|---|---|---|
| Rol **tiene** Usuario | Cada usuario tiene exactamente un rol; un rol puede no tener usuarios aún | Rol (1,1) — Usuario (0,N) |
| Rol **concede** Permiso | Un rol concede muchos permisos y un permiso puede estar en muchos roles | N:M (0,N) — (0,N) |
| Usuario **es** Funcionario de empresa | Especialización: solo algunos usuarios son funcionarios | Usuario (1,1) — Funcionario (0,1) |
| Empresa **emplea** Funcionario | Cada funcionario pertenece a una empresa | Empresa (1,1) — Funcionario (0,N) |
| Tipo de persona **clasifica** Persona | Trabajador o Invitado | Tipo (1,1) — Persona (0,N) |
| Estado de acceso **restringe** Persona | Activo o con prohibición de ingreso | Estado (1,1) — Persona (0,N) |
| Empresa **vincula** Persona | Los trabajadores pertenecen a una empresa; un invitado puede no tenerla | Empresa (0,1) — Persona (0,N) |
| Persona **realiza** Visita | Toda visita es de una persona | Persona (1,1) — Visita (0,N) |
| Estado de visita **describe** Visita | Pendiente, Aprobado, Dentro, Fuera… | Estado (1,1) — Visita (0,N) |
| Empresa **recibe** Visita | Empresa visitada (enruta la aprobación) | Empresa (0,1) — Visita (0,N) |
| Usuario **aprueba** Visita | Solo las visitas que requieren aprobación la tienen | Usuario (0,1) — Visita (0,N) |
| Usuario **registra** Visita | Quién creó el registro | Usuario (0,1) — Visita (0,N) |
| Visita **origina** Incidente | Un incidente puede asociarse a una visita | Visita (0,1) — Incidente (0,N) |
| Usuario **reporta** Incidente | Todo incidente tiene autor | Usuario (1,1) — Incidente (0,N) |
| Usuario **ejecuta** Registro de auditoría | Un login fallido de un correo inexistente no tiene usuario | Usuario (0,1) — Registro (0,N) |

**Tipos de relación:**
- **1:N:** todas, salvo dos.
- **N:M:** Rol–Permiso, resuelta con la tabla intermedia `rol_permisos`.
- **1:1 opcional (especialización):** Usuario–Funcionario de empresa.

## 2. Modelo lógico (DER)

Traduce el modelo conceptual a tablas con **claves primarias (PK), foráneas (FK) y únicas (UK)**, en notación
*pata de gallo*:

| Símbolo | Significado |
|---|---|
| `\|\|` | Exactamente uno |
| `o\|` | Cero o uno |
| `o{` | Cero o muchos |

```mermaid
erDiagram
    roles ||--o{ usuarios : "tiene"
    roles ||--o{ rol_permisos : "concede"
    permisos ||--o{ rol_permisos : "otorgado en"
    usuarios ||--o| funcionarios_empresa : "es"
    empresas ||--o{ funcionarios_empresa : "emplea"
    tipos_persona ||--o{ personas : "clasifica"
    persona_estados_acceso ||--o{ personas : "restringe"
    empresas |o--o{ personas : "vincula"
    personas ||--o{ visitas : "realiza"
    visita_estados ||--o{ visitas : "describe"
    empresas |o--o{ visitas : "recibe"
    usuarios |o--o{ visitas : "aprueba / registra"
    visitas |o--o{ incidentes : "origina"
    usuarios ||--o{ incidentes : "reporta"
    usuarios |o--o{ bitacora_auditoria : "ejecuta"

    roles {
        int id PK
        varchar nombre_rol UK
    }
    permisos {
        int id PK
        varchar nombre_permiso UK
        text descripcion
    }
    rol_permisos {
        int rol_id PK, FK
        int permiso_id PK, FK
    }
    usuarios {
        int id PK
        varchar nombre
        varchar email UK
        varchar password "hash BCrypt"
        int rol_id FK
        boolean esta_activo
    }
    funcionarios_empresa {
        int usuario_id PK, FK
        int empresa_id FK
    }
    empresas {
        int id PK
        varchar nombre
        varchar contacto_principal
    }
    tipos_persona {
        int id PK
        varchar nombre_tipo UK
    }
    persona_estados_acceso {
        int id PK
        varchar nombre_estado UK
    }
    personas {
        int id PK
        varchar nombre
        varchar documento_identidad UK
        int empresa_id FK
        int tipo_persona_id FK
        int estado_acceso_id FK
        varchar url_foto
    }
    visita_estados {
        int id PK
        varchar nombre_estado UK
    }
    visitas {
        int id PK
        int persona_id FK
        datetime fecha_entrada
        datetime fecha_salida
        int estado_visita_id FK
        varchar vehiculo_placa
        int visita_aprobada_por FK
        int empresa_destino_id FK
        datetime fecha_programada
        varchar motivo
        varchar codigo_pase UK
        int creado_por FK
        timestamp creado_en
    }
    incidentes {
        int id PK
        int visita_id FK
        int reportado_por_id FK
        datetime fecha
        text descripcion
    }
    bitacora_auditoria {
        bigint id PK
        int usuario_id FK
        timestamp fecha_hora
        varchar accion_realizada
        varchar tabla_afectada
        int registro_id_afectado
        text detalles "JSON"
    }
```

**Las 13 tablas por grupo:**

| Grupo | Tablas |
|---|---|
| Seguridad (RBAC) | `roles`, `permisos`, `rol_permisos` (intermedia N:M), `usuarios`, `funcionarios_empresa` (especialización) |
| Catálogos | `tipos_persona`, `persona_estados_acceso`, `visita_estados` |
| Operación | `empresas`, `personas`, `visitas`, `incidentes` |
| Auditoría | `bitacora_auditoria` |

## 3. Modelo físico

Define cómo se guarda todo en **MySQL 8**:

- **Motor:** InnoDB, por las transacciones ACID y las llaves foráneas.
- **Conjunto de caracteres:** `utf8mb4` / `utf8mb4_unicode_ci`, para nombres con tildes y ñ.

### 3.1 Tipos de datos

| Dato | Tipo | Motivo |
|---|---|---|
| Identificadores | `INT AUTO_INCREMENT` | Suficiente para el volumen de un complejo |
| Id de la bitácora | `BIGINT AUTO_INCREMENT` | Crece sin límite: una fila por acción auditada |
| Nombres, correos | `VARCHAR(100)` | Longitud acotada y búsquedas indexables |
| Documento de identidad | `VARCHAR(20)` | Puede tener letras (pasaporte) y ceros a la izquierda |
| Contraseña | `VARCHAR(255)` | Hash BCrypt (60 caracteres) con margen para otros algoritmos |
| Fechas de entrada/salida | `DATETIME` | Hora local del complejo, sin conversión de zona |
| `creado_en`, `fecha_hora` | `TIMESTAMP DEFAULT CURRENT_TIMESTAMP` | El motor fija el instante: no lo puede falsear la aplicación |
| Descripciones, detalles | `TEXT` | Longitud variable |
| Banderas | `BOOLEAN` | `esta_activo` |

### 3.2 Restricciones de integridad

| Restricción | Dónde | Qué garantiza |
|---|---|---|
| `PRIMARY KEY` | Todas las tablas | Identidad de cada fila |
| `PRIMARY KEY (rol_id, permiso_id)` | `rol_permisos` | Un permiso no se repite en el mismo rol |
| `PRIMARY KEY (usuario_id)` | `funcionarios_empresa` | Especialización 1:1: un funcionario, una empresa |
| `UNIQUE` | `roles.nombre_rol`, `permisos.nombre_permiso`, `usuarios.email`, `personas.documento_identidad`, `visitas.codigo_pase`, catálogos | Claves candidatas (base de la FNBC) |
| `NOT NULL` en FK | `usuarios.rol_id`, `personas.tipo_persona_id`, `visitas.persona_id`, `visitas.estado_visita_id`, `incidentes.reportado_por_id` | La cardinalidad mínima 1 del modelo conceptual |
| `CHECK chk_visita_salida_posterior` | `visitas` | La salida nunca es anterior a la entrada |
| `ON DELETE CASCADE` | `rol_permisos`, `funcionarios_empresa` | Al borrar un rol o usuario desaparecen sus filas dependientes |
| `ON DELETE RESTRICT` (por defecto) | Resto de FK | No se borra una empresa o persona con historial: se conserva la trazabilidad |

### 3.3 Triggers

| Trigger | Evento | Regla |
|---|---|---|
| `trg_bitacora_no_update` | `BEFORE UPDATE` en `bitacora_auditoria` | La bitácora es **inmutable** |
| `trg_bitacora_no_delete` | `BEFORE DELETE` en `bitacora_auditoria` | La bitácora es **inmutable** |
| `trg_funcionario_rol_valido_ins` | `BEFORE INSERT` en `funcionarios_empresa` | Solo un usuario con rol *Funcionario de Empresa* puede asociarse a una empresa |

### 3.4 Índices

Además de los que MySQL crea solos para PK, UNIQUE y FK:

| Índice | Columnas | Consulta que acelera |
|---|---|---|
| `idx_visitas_persona_estado` | `visitas(persona_id, estado_visita_id)` | ¿Esta persona tiene una visita abierta? (check-in, salida olvidada) |
| `idx_visitas_estado_empresa` | `visitas(estado_visita_id, empresa_destino_id)` | Bandeja de solicitudes pendientes de una empresa |
| `idx_bitacora_fecha` | `bitacora_auditoria(fecha_hora)` | Filtros por rango de fechas del visor de auditoría |
| `idx_bitacora_accion` | `bitacora_auditoria(accion_realizada)` | Filtros por tipo de acción |
| `idx_funcionarios_empresa` | `funcionarios_empresa(empresa_id)` | ¿Qué funcionarios notifico cuando llega un invitado a esta empresa? |

### 3.5 Seguridad física (mínimo privilegio)

La aplicación se conecta como `sica_app`, nunca como `root` (`db/grants.sql`):

| Tablas | Permisos de `sica_app` |
|---|---|
| Catálogos (`tipos_persona`, estados) | Solo `SELECT` |
| `visitas` | `SELECT, INSERT, UPDATE`: las visitas no se borran |
| `incidentes`, `bitacora_auditoria` | Solo `SELECT, INSERT` |

## 4. Normalización hasta 4FN

### 4.1 Cambios aplicados al modelo del enunciado

| # | Antes | Problema | Después |
|---|---|---|---|
| 1 | `personas.tipo_persona ENUM('Trabajador','Invitado')` | El dominio estaba en la estructura y no en los datos: ampliarlo exigía `ALTER TABLE`. Además era inconsistente con los demás estados, que sí son catálogos | Catálogo `tipos_persona` + FK `personas.tipo_persona_id` |
| 2 | `usuarios.empresa_id` (nulo salvo en funcionarios) | La columna solo tiene sentido si el rol es *Funcionario de Empresa*: depende del rol, genera nulos estructurales y permitía estados absurdos, como un guarda con empresa | Especialización 1:1 `funcionarios_empresa(usuario_id PK/FK, empresa_id FK)`, protegida por trigger |
| 3 | FK obligatorias declaradas como nulas | El modelo conceptual dice (1,1), pero la base aceptaba visitas sin persona o sin estado e incidentes sin autor | `NOT NULL` en esas FK |
| 4 | Sin regla temporal | Se podía guardar una salida anterior a la entrada | `CHECK chk_visita_salida_posterior` |

### 4.2 Dependencias funcionales (DF)

Notación: `X → Y` significa "X determina Y". Se listan las DF no triviales de cada tabla, y las claves candidatas
(CK) aparecen en **negrita**.

| Tabla | Claves candidatas | Dependencias funcionales |
|---|---|---|
| `roles` | **id**, **nombre_rol** | id → nombre_rol; nombre_rol → id |
| `permisos` | **id**, **nombre_permiso** | id → nombre_permiso, descripcion; nombre_permiso → id |
| `rol_permisos` | **(rol_id, permiso_id)** | Ninguna no trivial: la tabla es solo la clave |
| `usuarios` | **id**, **email** | id → nombre, email, password, rol_id, esta_activo; email → id |
| `funcionarios_empresa` | **usuario_id** | usuario_id → empresa_id |
| `empresas` | **id** | id → nombre, contacto_principal |
| `tipos_persona`, `persona_estados_acceso`, `visita_estados` | **id**, **nombre** | id → nombre; nombre → id |
| `personas` | **id**, **documento_identidad** | id → nombre, documento_identidad, empresa_id, tipo_persona_id, estado_acceso_id, url_foto; documento_identidad → id |
| `visitas` | **id**, **codigo_pase** (si no es nulo) | id → persona_id, fechas, estado_visita_id, vehiculo_placa, visita_aprobada_por, empresa_destino_id, motivo, codigo_pase, creado_por, creado_en |
| `incidentes` | **id** | id → visita_id, reportado_por_id, fecha, descripcion |
| `bitacora_auditoria` | **id** | id → usuario_id, fecha_hora, accion_realizada, tabla_afectada, registro_id_afectado, detalles |

### 4.3 Verificación forma por forma

**1FN: valores atómicos, sin grupos repetidos y con clave primaria.**

Todas las tablas tienen PK, y ninguna guarda listas ni columnas repetidas (no hay `telefono1`, `telefono2`). Los
permisos de un rol no se guardan como texto separado por comas, sino como filas en `rol_permisos`.

*Caso especial:* `bitacora_auditoria.detalles` guarda un JSON. Se considera un valor atómico para el modelo
relacional por tres razones:
- es una **instantánea inmutable** del evento auditado;
- nunca se actualiza por partes;
- ninguna restricción de integridad depende de su contenido.

Descomponerlo en tablas obligaría a un esquema distinto por cada tipo de acción, y una bitácora debe registrar
cualquier acción futura sin cambiar su estructura.

**2FN: 1FN y ningún atributo no clave depende de una parte de la clave.**

Solo `rol_permisos` tiene clave compuesta y **no tiene atributos no clave**, así que cumple trivialmente. El resto de
las tablas tiene clave simple, donde la dependencia parcial es imposible.

**3FN: 2FN y ningún atributo no clave depende de otro atributo no clave (sin dependencias transitivas).**

- `visitas` guarda `persona_id`, no el nombre ni el documento de la persona. Si los guardara, habría
  `id → persona_id → nombre`.
- `usuarios` guarda `rol_id`, no `nombre_rol`.
- Nombres de empresa y de estado se obtienen por FK, nunca se copian.
- El cambio 2 eliminó la única dependencia condicionada a un atributo no clave: la empresa del usuario, que solo
  existía según el rol.

**FNBC (Boyce-Codd): todo determinante es clave candidata.**

En cada DF de la tabla 4.2, el lado izquierdo es una clave candidata. Los únicos determinantes alternativos son
`email`, `documento_identidad`, `codigo_pase` y los nombres de catálogo, y todos son `UNIQUE`, es decir, claves
candidatas declaradas.

**4FN: FNBC y ninguna dependencia multivaluada no trivial.**

Una dependencia multivaluada `X →→ Y` aparece cuando una tabla mezcla **dos hechos independientes de muchos
valores** sobre la misma entidad.

*Contraejemplo* que el diseño evita: una tabla `usuario_rol_empresa(usuario, rol, empresa)` en la que un usuario
pudiera tener varios roles y varias empresas. Habría `usuario →→ rol` y `usuario →→ empresa`, y habría que guardar el
producto cartesiano de ambos para no perder información.

En SICA cada hecho de muchos valores vive en su propia tabla:

| Hecho multivaluado | Tabla |
|---|---|
| Permisos de un rol | `rol_permisos` (binaria, sin otros atributos) |
| Visitas de una persona | `visitas` (una fila por visita, con identidad propia) |
| Incidentes de una visita | `incidentes` |
| Funcionarios de una empresa | `funcionarios_empresa` |

Ninguna tabla combina dos de ellos, por lo que no existen dependencias multivaluadas no triviales: **el esquema está
en 4FN**.

### 4.4 Anomalías que la normalización evita

| Anomalía | Ejemplo en un diseño sin normalizar | Cómo la evita SICA |
|---|---|---|
| De actualización | Cambiar el nombre de una empresa en 300 visitas | Se cambia una sola fila de `empresas` |
| De inserción | No poder crear el tipo de persona "Contratista" sin alterar la tabla | Basta un `INSERT` en `tipos_persona` |
| De borrado | Al borrar la última visita de una persona se pierde la persona | `personas` y `visitas` están separadas; además `RESTRICT` protege el historial |
| Inconsistencia | Un guarda asociado a una empresa | El trigger de `funcionarios_empresa` lo rechaza |

### 4.5 Verificación automática

Las pruebas de integración (`src/test/java/com/acme/sica/it/FlujosAccesoIntegrationTest.java`) levantan **MySQL 8
real** con estos mismos scripts y comprueban:

- los 4 flujos de acceso del enunciado;
- que un funcionario guarde su empresa en la especialización y la pierda al cambiar de rol;
- que la base **rechace** asociar una empresa a quien no es funcionario.

```bash
./mvnw verify -Pintegration
```
