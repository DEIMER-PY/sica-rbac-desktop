# SICA — Sistema Integrado de Control de Acceso · Zona Acme

[![CI](https://github.com/DEIMER-PY/sica-rbac-desktop/actions/workflows/ci.yml/badge.svg)](https://github.com/DEIMER-PY/sica-rbac-desktop/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange) ![JavaFX 21](https://img.shields.io/badge/JavaFX-21-blue) ![MySQL 8](https://img.shields.io/badge/MySQL-8-4479A1)

Aplicación de escritorio **JavaFX + MySQL** para controlar el acceso de trabajadores e invitados al complejo empresarial
"Zona Acme". Incluye control de acceso basado en roles (**RBAC**) almacenado en la base de datos, una **bitácora de
auditoría inmutable** alimentada desde la capa de servicio y notificaciones **en tiempo real entre equipos**.

![Inicio con el tablero de visitas de hoy](docs/img/kanban.png)

## Tabla de contenido
1. [El problema](#1-el-problema)
2. [Funcionalidades](#2-funcionalidades)
3. [Modelo de datos (ER)](#3-modelo-de-datos-er)
4. [Arquitectura](#4-arquitectura)
5. [Patrones de diseño](#5-patrones-de-diseño)
6. [Principios SOLID](#6-principios-solid)
7. [Lambdas y Streams](#7-lambdas-y-streams)
8. [Seguridad](#8-seguridad)
9. [Accesibilidad](#9-accesibilidad)
10. [Instalación y ejecución](#10-instalación-y-ejecución)
11. [Credenciales de prueba por rol](#11-credenciales-de-prueba-por-rol)
12. [Guion de demostración](#12-guion-de-demostración)
13. [Pruebas y calidad](#13-pruebas-y-calidad)
14. [Flujo de trabajo Git](#14-flujo-de-trabajo-git)
15. [Propuestas adicionales](#15-propuestas-adicionales)

---

## 1. El problema

En el complejo, el control de acceso se hacía con planillas en papel. Eso causaba:

- **No se sabe quién está dentro.** En una emergencia no hay un listado confiable para evacuar.
- **Invitados sin anunciar** esperan en portería mientras el guarda llama por teléfono a la empresa.
- **Casos especiales sin regla clara:** el trabajador que olvidó el carnet, o la visita que nunca registró su salida.
- **Nadie responde por los cambios:** no queda rastro de quién aprobó, bloqueó o modificó algo.

SICA digitaliza el proceso con permisos por rol, aprobación en línea por la empresa visitada y una bitácora que ni
siquiera el administrador puede alterar.

## 2. Funcionalidades

| Módulo | Qué hace | Roles |
|---|---|---|
| **Inicio** | Saludo con el resumen del día, indicadores con tendencia, **kanban de visitas de hoy** (por aprobar → esperados → dentro → salieron; se arrastran las tarjetas o se usa su botón) y **ocupación por edificio** | Todos (cada uno ve lo suyo) |
| **Portería** | Busca a la persona por documento y aplica el escenario que corresponda (ver abajo). Hace check-in y check-out, lista las visitas esperadas hoy y las personas dentro | Guarda, Supervisor |
| **Solicitudes y pre-registro** | Bandeja **en vivo** de solicitudes de la empresa del funcionario, con el **tiempo de espera** en color (aprobar o rechazar con motivo). **Agenda de invitados** por día y pre-registro con atajos de fecha y hora y **pase QR** | Funcionario |
| **Personas** | CRUD de trabajadores e invitados; bloquear y desbloquear el acceso | Supervisor, Admin |
| **Empresas / Usuarios y roles** | Empresas como tarjetas de edificio (funcionarios, dentro ahora, visitas de 14 días). Usuarios con filtro por rol y **matriz editable rol × permiso** | Admin |
| **Historial de visitas** | **Cronograma** por día con barras de entrada a salida (o tabla), filtros y exportación. Un funcionario solo ve las visitas a su empresa | Supervisor, Funcionario |
| **Incidentes** | **Línea de tiempo** con cifras (7 y 30 días, reincidentes) y detalle de cada incidente | Supervisor |
| **Reportes** | Gráficos (ingresos por hora, por empresa, estados) y exportación **PDF/CSV** | Supervisor, Admin |
| **Bitácora de auditoría** | Acciones legibles por categoría (accesos, alertas, sesiones…), ritmo por hora y panel de detalle; se actualiza en vivo y se exporta | Supervisor, Admin |
| **Modo evacuación** | **Pase de lista agrupado por edificio**: cada edificio muestra cuántos faltan y filtra la lista; se marca «a salvo» con clic o barra espaciadora. Exportable a PDF | Guarda, Supervisor |
| **Proyección en vivo** | Pantalla para proyector con el QR del portal móvil y la actividad anonimizada | Supervisor, Admin |

**Los cuatro escenarios de ingreso del enunciado:**

1. **Invitado pre-registrado:** el guarda lo encuentra en la lista de esperados y le da ingreso directo.
2. **Invitado no anunciado:** se crea una solicitud *Pendiente de Aprobación* y la empresa la recibe al instante.
3. **Trabajador sin carnet:** queda *Pendiente de Aprobación por Olvido* y su empresa confirma la identidad.
4. **Salida olvidada:** si la persona tiene una visita abierta de un día anterior, el sistema la cierra como
   *Cerrada por Sistema (Salida Olvidada)* antes de abrir la nueva, y deja el cierre auditado.

Además: una persona **bloqueada** recibe ingreso denegado (y queda auditado), y una solicitud repetida se retoma
en lugar de duplicarse.

**Avisos en tiempo real según el rol** (también entre equipos distintos): el funcionario recibe las solicitudes de su
empresa y un aviso cuando su invitado llega; portería, la aprobación o el rechazo; seguridad, los intentos de ingreso
denegados, los incidentes nuevos y las salidas olvidadas. Nadie recibe aviso de sus propias acciones.

## 3. Modelo de datos (ER)

El modelo del enunciado se **normalizó hasta 4FN**. El documento completo está en
[docs/base-de-datos.md](docs/base-de-datos.md) e incluye el modelo conceptual, el lógico (DER) y el físico, las
dependencias funcionales, la verificación forma por forma y las cardinalidades.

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

**Cambios respecto al enunciado** (marcados `[NORM]` en `db/schema.sql`):
1. `tipo_persona` ENUM → catálogo `tipos_persona` + FK, igual que los demás estados.
2. `usuarios.empresa_id` → especialización 1:1 `funcionarios_empresa`. Solo un *Funcionario de Empresa* puede tener
   empresa, y un trigger lo garantiza.
3. `NOT NULL` en las FK con cardinalidad mínima 1 (visita→persona, visita→estado, incidente→autor) y
   `CHECK` de salida posterior a la entrada.

- **Bitácora inmutable, con dos capas de defensa:**
  - Los triggers `trg_bitacora_no_update` y `trg_bitacora_no_delete` rechazan cualquier `UPDATE` o `DELETE`.
  - El usuario de la aplicación `sica_app` solo tiene `SELECT, INSERT` sobre esa tabla (`db/grants.sql`).
- **Scripts:**
  - `db/schema.sql`: modelo físico (tipos, índices, triggers, `CHECK`).
  - `db/data.sql`: 5 roles, 24 permisos, la matriz rol-permiso y datos demo.
  - `db/grants.sql`: mínimo privilegio para `sica_app`.

## 4. Arquitectura

La interfaz sigue **MVC** (paquetes `model`, `view`, `controller`), como pide el enunciado. Por debajo, el núcleo
está organizado como **arquitectura hexagonal (puertos y adaptadores)**:

```mermaid
flowchart LR
    subgraph Entrada["Adaptadores de entrada"]
        FX["JavaFX<br/>controller + view (MVC)"]
        GW["Portal móvil HTTP<br/>gateway (opcional)"]
    end
    subgraph Nucleo["Núcleo de la aplicación"]
        PX["SecuredServiceProxy<br/>RBAC + auditoría"]
        SV["service<br/>(puertos de entrada)"]
        AC["acceso<br/>Strategy · Chain · Factory"]
        MD["model<br/>entidades, State"]
        EV["events<br/>EventBus · AuditLogger"]
        RP["repository<br/>(puertos de salida: interfaces)"]
    end
    subgraph Salida["Adaptadores de salida"]
        JD["repository.jdbc<br/>JDBC + HikariCP"]
        RE["report<br/>PDF · CSV"]
    end
    DB[("MySQL<br/>sica")]
    FX --> PX
    GW --> PX
    PX --> SV --> AC --> MD
    SV --> RP
    SV --> EV
    JD -. implementa .-> RP
    JD --> DB
    DB -. "RemoteEventPoller (bitácora)" .-> EV
    EV -. "Observer" .-> FX
    EV -. "SSE" .-> GW
```

| Paquete | Rol hexagonal | Contenido |
|---|---|---|
| `model` | Dominio | Entidades (`Persona`, `Visita`…), máquina de estados `EstadoVisita`, roles y permisos |
| `service` | Puertos de entrada | Interfaces anotadas con `@RequiresPermission` y `@Audited` |
| `service.impl` | Casos de uso | Implementaciones; solo `config` las instancia |
| `acceso` | Dominio | Reglas de ingreso: estrategias, cadena de validación y fábrica de visitas |
| `repository` | Puertos de salida | **Solo interfaces**, incluido `UnitOfWork` para transacciones |
| `repository.jdbc` | Adaptador de salida | `AbstractJdbcRepository`, `TransactionManager` y repositorios JDBC |
| `security` | Transversal | `SecuredServiceProxy`, `SessionContext`, `PasswordHasher` (BCrypt) |
| `events` | Transversal | `EventBus`, `DomainEvent`, `AuditLogger` (puerto), `RemoteEventPoller` |
| `controller`, `view` | Adaptador de entrada | Pantallas JavaFX (FXML + CSS) |
| `gateway` | Adaptador de entrada | Portal móvil HTTP **opcional** (solo JDK, sin frameworks) |
| `config` | Raíz de composición | `AppContext` cablea todas las dependencias a mano |

**Las reglas de arquitectura se verifican con pruebas automáticas.**
`src/test/java/com/acme/sica/arquitectura/ArquitecturaTest.java` usa **ArchUnit** para comprobar en cada build que:

1. El núcleo no depende de JavaFX, `java.sql`, JDBC, controladores, vistas ni del gateway.
2. `model` es puro.
3. `repository` contiene solo interfaces.
4. Los controladores no acceden a repositorios ni a `service.impl`.
5. El adaptador JDBC no conoce servicios ni la UI.
6. Solo `config` instancia `service.impl`.
7. No hay ciclos entre paquetes.

Una consecuencia práctica: el portal móvil se agregó **sin tocar una sola línea del núcleo**. Es solo otro adaptador
de entrada que reutiliza los mismos servicios, permisos y bitácora.

**Tiempo real entre equipos sin servidor adicional:**
1. Cada acción auditada queda en `bitacora_auditoria`.
2. `RemoteEventPoller` consulta las filas nuevas cada 1,5 s (`WHERE id > último`) y las publica en el `EventBus` como
   `DomainEvent`.
3. Las pantallas suscritas se actualizan con `Platform.runLater`.

Así, el guarda en un computador y la funcionaria en otro se ven en vivo solo con compartir la base de datos.

## 5. Patrones de diseño

| # | Patrón | Dónde | Por qué |
|---|---|---|---|
| 1 | **Singleton** | `DataSourceProvider`, `AppConfig`, `EventBus`, `SessionContext` | Un único pool de conexiones, una configuración, un bus y una sesión por proceso |
| 2 | **Factory** | `view/ViewFactory`, `acceso/VisitaFactory` | `ViewFactory` crea cada vista con su controlador ya inyectado. `VisitaFactory` arma la visita correcta según el escenario |
| 3 | **Strategy** | `acceso/strategy/*` (`PreRegistrado`, `SolicitudAprobacion`, `Trabajador`), `report/ReportExporter` (PDF, CSV) | Cada flujo de ingreso o formato de exportación es intercambiable. Uno nuevo no modifica los existentes |
| 4 | **Observer** | `events/EventBus` + suscriptores en los controladores | Las pantallas reaccionan a eventos de dominio sin acoplarse a quien los produce |
| 5 | **Proxy** | `security/SecuredServiceProxy` (`java.lang.reflect.Proxy`) | Verifica `@RequiresPermission` contra la BD **antes** de cada método y escribe en la bitácora `@Audited` **después**. Así RBAC y auditoría viven en la capa de servicio sin duplicar código |
| 6 | **Template Method** | `repository/jdbc/AbstractJdbcRepository` | Centraliza conexión, mapeo con `RowMapper`, cierre de recursos y traducción de errores. Cada repositorio solo aporta su SQL |
| 7 | **Chain of Responsibility** | `acceso/chain/*`: `PersonaBloqueada` → `SalidaOlvidada` → `SolicitudDuplicada` → `EjecutarEstrategia` | Cada regla del check-in es un eslabón independiente y reordenable |
| 8 | **State** | `model/EstadoVisita` | Cada estado declara sus transiciones válidas (`PENDIENTE → APROBADO/RECHAZADO/EXPIRADO`, `DENTRO → FUERA/CERRADA_SISTEMA`…). Una transición ilegal es imposible |
| 9 | **Builder** | `Visita.builder()`, `Persona`, `RegistroAuditoria` | Construye entidades con muchos campos opcionales y valida sus invariantes al final |
| 10 | **Command** | `view/CommandPalette.Comando` | Cada acción de la interfaz es un objeto ejecutable con nombre, ícono y atajo. La paleta `Ctrl+K`, la ayuda `F1` y los atajos salen de la misma lista |
| 11 | **Unit of Work** | `repository/UnitOfWork` ← `TransactionManager` | Los casos de uso de varias escrituras (cerrar la salida olvidada y abrir el nuevo ingreso) son atómicos sin depender de JDBC |

## 6. Principios SOLID

| Principio | Cómo se aplica |
|---|---|
| **S** — Responsabilidad única | Un servicio por agregado (`PersonaService`, `AccesoService`…). Los controladores solo median entre la vista y los servicios. `AuditLogger` solo audita y `PasswordHasher` solo cifra |
| **O** — Abierto/cerrado | Un escenario de ingreso nuevo es una `IngresoStrategy` nueva y un formato de reporte es un `ReportExporter` nuevo. El portal móvil se agregó sin modificar el núcleo |
| **L** — Sustitución de Liskov | Cualquier implementación de `VisitaRepository` (JDBC o un *mock* en pruebas) se comporta igual frente a los servicios. Todas las estrategias cumplen el mismo contrato |
| **I** — Segregación de interfaces | Puertos pequeños y específicos (`AuditLogger`, `UnitOfWork`, un repositorio por agregado, `Disposable` para vistas que liberan suscripciones) |
| **D** — Inversión de dependencias | Los servicios dependen de **interfaces** de repositorio y de `UnitOfWork`, nunca de JDBC. `AppContext` decide las implementaciones (inyección manual por constructor) |

## 7. Lambdas y Streams

- **`RowMapper` como lambda:** cada repositorio mapea un `ResultSet` con una expresión `rs -> new Empresa(...)`.
- **Reportes:** agregaciones con `Collectors.groupingBy` / `counting` por hora, empresa y estado.
- **Filtros de tabla:** `FilteredList` con predicados combinados para búsqueda en vivo.
- **EventBus:** `subscribe(Predicate<DomainEvent>, Consumer<DomainEvent>)` filtra y reacciona con lambdas.
- **Tareas en segundo plano:** `Fx.async(Supplier, Consumer)` ejecuta en un hilo aparte y devuelve el resultado a la UI.
- **Exportación:** se parametriza con `Function<LocalDateTime[], TablaReporte>`.

## 8. Seguridad

- **Contraseñas:** se guardan con hash **BCrypt** (jBCrypt).
- **Inicios de sesión:** se auditan tanto los exitosos como los fallidos, y los usuarios inactivos no pueden entrar.
- **RBAC en la base de datos:** la matriz `rol_permisos` se edita desde la app. El menú solo muestra lo que el rol puede
  usar y, además, **cada llamada al servicio se valida** (si alguien invoca un método sin permiso, recibe
  `AccessDeniedException` y el intento queda registrado).
- **Mínimo privilegio en MySQL:** la app no usa `root` sino `sica_app`, que no puede alterar la bitácora.
- **Configuración y secretos:** precedencia variables de entorno > `config.local.properties` > `application.properties`.
  `.env` y `config.local.properties` están en `.gitignore`.

## 9. Accesibilidad

- Navegación completa por teclado:

  | Atajo | Acción |
  |---|---|
  | `Ctrl+K` | Paleta de comandos: buscar cualquier módulo o acción, sin tildes ni mayúsculas |
  | `F1` | Ayuda con todos los atajos |
  | `Ctrl+1…9` | Abrir los módulos (el número aparece en cada entrada del menú) |
  | `Ctrl+T` | Cambiar entre tema claro y oscuro |
  | `Ctrl++` / `Ctrl+-` | Escala de fuente |
  | `Ctrl+L` | Cerrar sesión |
  | `Enter` | Buscar por documento |

- Foco visible en todos los controles.
- Tema claro/oscuro y **modo de alto contraste** (AtlantaFX Primer).
- `accessibleText` en íconos, botones, fotos, KPI y filas de actividad, para lectores de pantalla.
- El estado nunca se comunica solo con color: siempre lleva ícono y texto (*Aprobado*, *Dentro*…).
- El formulario móvil opcional usa etiquetas reales, mensajes `aria-live`, objetivos táctiles de 48 px y respeta
  `prefers-reduced-motion` y el modo oscuro del teléfono.

## 10. Instalación y ejecución

**Requisitos:**
- **JDK 21**. No hace falta instalar Maven: se incluye `mvnw`.
- **Docker** (para MySQL).

Funciona en Windows, macOS y Linux. La CI compila y prueba en los tres.

### Opción A: contenedor MySQL del curso (`jardineria-mysql`, puerto 3307)
```bash
# Windows
.\scripts\db-load.ps1
# macOS / Linux
./scripts/db-load.sh
```
El script crea la base `sica`, los datos demo y el usuario `sica_app`. Solo toca la base `sica`.
Puedes verla en phpMyAdmin (`http://localhost:8090`).

### Opción B: MySQL propio del repositorio
```bash
cp .env.example .env          # ajustar contraseñas
docker compose up -d          # MySQL 8.4 en el puerto 3308; carga schema, data y grants automáticamente
```
Luego apunta la app a ese puerto, con la variable de entorno
`SICA_DB_URL=jdbc:mysql://localhost:3308/sica?useSSL=false&allowPublicKeyRetrieval=true` o con un archivo
`config.local.properties`.

### Ejecutar la aplicación
```bash
./mvnw javafx:run             # Windows: .\mvnw.cmd javafx:run
```

### Instaladores nativos (sin Java instalado)
Cada versión publicada (`v1.0.0`…) trae en **Releases** un instalador por sistema, generado por GitHub Actions
(`.github/workflows/release.yml`):

| Sistema | Archivo | Instalación |
|---|---|---|
| Windows | `SICA-1.0.0.msi` | Asistente con acceso directo en el escritorio y en el menú Inicio |
| macOS | `SICA-1.0.0.dmg` | Arrastrar SICA a Aplicaciones |
| Linux (Debian/Ubuntu) | `sica_1.0.0_amd64.deb` | `sudo apt install ./sica_1.0.0_amd64.deb` |

Los instaladores llevan su propio runtime de Java reducido con `jlink` (unos 80 MB) a los módulos que la app usa.
La base de datos sigue siendo la de los pasos anteriores; su dirección se cambia con la variable `SICA_DB_URL`.

Para generar el instalador del sistema actual en local:
```bash
bash scripts/empaquetar.sh            # .msi (Windows, requiere WiX 3), .dmg (macOS) o .deb (Linux)
bash scripts/empaquetar.sh app-image  # carpeta ejecutable, sin instalador ni WiX
```

## 11. Credenciales de prueba por rol

La pantalla de inicio de sesión tiene accesos rápidos a estas cuentas.

| Rol | Correo | Contraseña | Qué puede hacer |
|---|---|---|---|
| Superusuario | `admin@acme.com` | `Admin2026*` | Todo, incluida la matriz de permisos |
| Supervisor de Seguridad | `supervisor@acme.com` | `Super2026*` | Personas, portería, incidentes, reportes, bitácora, evacuación, proyección |
| Guarda de Seguridad | `guarda@acme.com` | `Guarda2026*` | Portería (check-in / check-out), registrar personas, evacuación |
| Funcionario de Empresa (NovaTech) | `funcionario@acme.com` | `Func2026*` | Aprobar/rechazar solicitudes de su empresa, pre-registrar invitados |
| Funcionario de Empresa (Andina Data) | `funcionaria2@acme.com` | `Func2026*` | Ídem, para otra empresa (demuestra el enrutamiento) |
| Usuario inactivo | `inactivo@acme.com` | `Guarda2026*` | No puede entrar (el intento queda auditado) |
| Kiosco de Autoservicio | `kiosco@acme.com` | `Kiosco2026*` | Identidad técnica del portal móvil: solo crear solicitudes |

> Son credenciales de **demostración**. En producción se cambian, igual que la contraseña de `sica_app` en `db/grants.sql`.

## 12. Guion de demostración

**Tiempo real con dos equipos (o dos ventanas):**
1. Equipo 1: inicia sesión como **guarda**. Equipo 2: inicia sesión como **funcionario** (NovaTech).
2. El guarda busca un documento que no existe, registra al invitado y elige *NovaTech*. La solicitud queda *Pendiente*.
3. En el equipo 2 aparece una notificación y la solicitud entra sola a la bandeja. El funcionario la aprueba.
4. En el equipo 1 el estado cambia a *Aprobado* y el guarda confirma el ingreso.
5. Como **supervisor**, abre la bitácora: cada paso aparece con su autor, fecha y detalles en JSON.

**Otros casos para mostrar:**
- **Salida olvidada:** busca a *Jorge Ramírez*, que sigue *Dentro* desde un día anterior.
- **Persona bloqueada:** busca a *Mateo Bloqueado* (documento `3003003001`); el ingreso se deniega y queda auditado.
- **Evacuación:** abre *Modo evacuación* y exporta el PDF.

| | |
|---|---|
| ![Inicio de sesión](docs/img/login.png) | ![Inicio](docs/img/inicio.png) |
| ![Portería](docs/img/porteria.png) | ![Solicitudes y agenda](docs/img/solicitudes.png) |
| ![Historial en cronograma](docs/img/historial.png) | ![Incidentes](docs/img/incidentes.png) |
| ![Modo evacuación por edificio](docs/img/evacuacion.png) | ![Empresas](docs/img/empresas.png) |
| ![Usuarios y roles](docs/img/usuarios.png) | ![Bitácora de auditoría](docs/img/bitacora.png) |

## 13. Pruebas y calidad

```bash
./mvnw verify                    # pruebas unitarias + ArchUnit
./mvnw verify -Pintegration      # pruebas de integración contra MySQL real (Testcontainers, requiere Docker)
```

- **Unitarias (JUnit 5 + Mockito):**
  - transiciones de `EstadoVisita`;
  - `SecuredServiceProxy`: permiso denegado y auditoría;
  - autenticación (BCrypt, usuario inactivo);
  - validaciones de personas;
  - portal móvil: servidor HTTP real en un puerto libre, límite por IP, campo trampa y SSE.
- **Arquitectura:** 7 reglas de ArchUnit (ver sección 4).
- **Integración:** los 4 escenarios de ingreso de punta a punta contra MySQL 8 en un contenedor, más RBAC, bitácora
  inmutable, eventos entre instancias y el alcance por empresa del historial (`-Pintegration`: 80 pruebas en total).
- **CI:** GitHub Actions compila y prueba en Ubuntu, Windows y macOS, y ejecuta la integración en Ubuntu.

## 14. Flujo de trabajo Git

- **Git Flow:**
  - `main` guarda las versiones publicadas y `develop` integra el trabajo.
  - Cada funcionalidad se desarrolla en `feature/*` y se integra con `--no-ff`, para que la historia muestre cada rama.
  - Para publicar se usa `release/*` y para correcciones urgentes `hotfix/*`.
- **Conventional Commits** (`feat(acceso): …`, `fix(ui): …`, `docs(readme): …`), validados por el hook
  `.githooks/commit-msg`. Para activarlo: `git config core.hooksPath .githooks`. Ver [CONTRIBUTING.md](CONTRIBUTING.md).

```bash
git log --oneline --graph --first-parent develop   # una línea por funcionalidad integrada
```

## 15. Propuestas adicionales

> Las secciones anteriores cubren todos los requisitos del enunciado. Lo que sigue son **extras opcionales**:
> la aplicación JavaFX funciona completa sin ellos.

### 15.1 Demo en clase: portal móvil + proyección en vivo
Permite que **15–20 personas participen desde su celular**, sin instalar nada:

1. La pantalla JavaFX **Proyección en vivo** se proyecta en el salón. Muestra un QR.
2. Cada compañero lo escanea y llena un formulario de solicitud de ingreso (nombre, documento, empresa, motivo).
3. El funcionario aprueba desde la app JavaFX. El celular cambia en vivo a **"¡Ingreso aprobado!"** y la proyección
   muestra la actividad con los nombres abreviados ("Valentina R.").

| Proyección (JavaFX) | Celular |
|---|---|
| ![Proyección](docs/img/proyeccion.png) | ![Celular](docs/img/movil-aprobado.png) |

```bash
.\scripts\portal-movil.ps1                 # misma WiFi: el QR usa la IP local
./scripts/portal-movil.sh
# Desde Internet, sin abrir puertos (Cloudflare Quick Tunnel, gratis y sin cuenta):
cloudflared tunnel --url http://localhost:8088
.\scripts\portal-movil.ps1 -Url https://<subdominio>.trycloudflare.com
```

Cómo está hecho:
- **Sin Spring ni frameworks web:** usa `com.sun.net.httpserver.HttpServer`, que viene en el JDK, con *virtual
  threads* de Java 21 y **Server-Sent Events** para el seguimiento en vivo.
- **Mínimo privilegio:** se autentica como el rol *Kiosco de Autoservicio*, que solo puede crear solicitudes. Todo pasa
  por el mismo `SecuredServiceProxy` y queda en la bitácora.
- **Protección contra abuso:**
  - límite de 4 solicitudes por minuto por IP;
  - campo trampa (*honeypot*) contra bots;
  - tickets de seguimiento aleatorios de 144 bits;
  - cabeceras CSP y `nosniff`;
  - formulario limitado a 4 KB;
  - los errores internos nunca exponen detalles técnicos.

### 15.2 Evolución: SICA Cloud + IA (C# / .NET), propuesta de diseño
Gracias a la inversión de dependencias, la app JavaFX podría consumir una API remota con solo cambiar los adaptadores
del paquete `repository`. La propuesta reutiliza **el mismo esquema MySQL**:

- **Backend:**
  - ASP.NET Core 8 Web API + EF Core (Pomelo MySQL);
  - JWT con políticas por permiso, que es el mismo RBAC;
  - **SignalR** para el tiempo real;
  - panel web en Blazor.
- **IA local y gratuita** con **Ollama** (Llama 3 / Qwen 2.5), integrada mediante `Microsoft.Extensions.AI`:
  - **Consultas en lenguaje natural** sobre la bitácora, por ejemplo *"¿quién entró a NovaTech después de las 20:00?"*.
    Se traducen a SQL de solo lectura validado con una lista blanca.
  - Resumen y clasificación de severidad de incidentes.
  - Detección de anomalías: salidas olvidadas recurrentes y accesos fuera de horario.
  - OCR del documento de identidad para llenar el registro automáticamente.
- **Automatización con n8n:** aviso al anfitrión por correo o Telegram cuando llega su invitado, y reporte diario.
- **Hosting gratuito:** Azure for Students, Oracle Cloud Always Free.

---

**Autor:** [DEIMER-PY](https://github.com/DEIMER-PY) · Proyecto del curso de Programación en Java · Noviembre de 2026
