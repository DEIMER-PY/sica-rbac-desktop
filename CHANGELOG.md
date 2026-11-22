# Cambios

Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/); versiones con [SemVer](https://semver.org/lang/es/).

## [1.1.0] — 2026-11-22

### Añadido
- **Inicio:** kanban de las visitas del día (por aprobar → esperados → dentro → salieron), con arrastrar y soltar o
  botón por tarjeta según los permisos, y tablero de ocupación por edificio.
- **Solicitudes y pre-registro:** tiempo de espera de cada solicitud en color, agenda de invitados por día con su
  pase QR y atajos de fecha y hora en el formulario.
- **Historial de visitas:** cronograma por día con barras de entrada a salida (se conserva la vista de tabla).
- **Incidentes:** línea de tiempo con cifras (7 y 30 días, reincidentes) y panel de detalle.
- **Bitácora:** acciones legibles por categoría, ritmo de actividad por hora y panel de detalle de cada registro.
- **Empresas y usuarios:** empresas como tarjetas de edificio con su actividad; usuarios con filtro por rol.
- **Modo evacuación:** pase de lista agrupado por edificio; cada edificio muestra cuántos faltan y filtra la lista.
- **Avisos por rol en tiempo real:** ingreso denegado e incidentes nuevos para seguridad, salidas olvidadas, y
  «Su invitado llegó» para el funcionario anfitrión.
- **Apariencia:** perfiles tipo Ubuntu (tema, acento, tamaño de texto, densidad y esquinas) y nuevo logotipo.
- **Inicio de sesión:** tarjeta con luz de estado (escribiendo, verificando, denegado, concedido) y opción de
  recordar el correo.
- Ícono de la app y de los instaladores generado a partir del logotipo.

### Corregido
- Un funcionario veía en el historial y en el kanban las visitas de otras empresas.
- Confirmar un ingreso podía dejar a la misma persona dos veces «Dentro»; ahora se cierra la visita anterior como
  salida olvidada, igual que en portería.
- La selección de los desplegables no se distinguía (fondo transparente).
- Alto contraste: letras de las placas de edificio y tarjetas atenuadas en los módulos nuevos.
- Recortes de texto en la cabecera, en portería y en el menú contraído.

### Pruebas
- Integración contra MySQL real: alcance por empresa del historial, nombre de la persona en los eventos de ingreso y
  visitas abiertas duplicadas.

## [1.0.0] — 2026-11-20
- Primera versión: los 4 escenarios de ingreso, RBAC en base de datos, bitácora inmutable, reportes, evacuación,
  tiempo real entre equipos, portal móvil e instaladores nativos.
