#!/usr/bin/env bash
# Genera el instalador nativo de SICA para el sistema operativo actual con jpackage (JDK 21).
#   Windows -> .msi (requiere WiX 3)   macOS -> .dmg   Linux -> .deb
# Uso: scripts/empaquetar.sh [tipo]     (tipo opcional: msi | exe | dmg | pkg | deb | rpm | app-image)
# El runtime se reduce con jlink a los módulos que la app usa: el instalador no requiere Java instalado.
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION=$(./mvnw -q -B help:evaluate -Dexpression=project.version -DforceStdout | sed 's/-SNAPSHOT//')
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) SO=windows; TIPO=${1:-msi}; ICONO=packaging/sica.ico ;;
  Darwin*)              SO=macos;   TIPO=${1:-dmg}; ICONO=packaging/sica.icns ;;
  *)                    SO=linux;   TIPO=${1:-deb}; ICONO=src/main/resources/images/sica-icon.png ;;
esac

# jdeps no detecta lo que se carga por reflexión o ServiceLoader (fechas en español, TLS, charsets).
MODULOS=java.base,java.desktop,java.logging,java.management,java.naming,java.net.http,java.prefs,java.scripting,\
java.security.sasl,java.sql,java.xml,jdk.charsets,jdk.crypto.ec,jdk.httpserver,jdk.jfr,jdk.localedata,\
jdk.unsupported,jdk.unsupported.desktop,jdk.zipfs

echo ">> Compilando SICA $VERSION para $SO ($TIPO)"
./mvnw -q -B -DskipTests package
rm -rf target/jpackage && mkdir -p target/jpackage/entrada
cp target/sica-rbac-desktop-*-all.jar target/jpackage/entrada/sica.jar

OPCIONES=()
case "$SO" in
  windows) OPCIONES=(--win-menu --win-shortcut --win-dir-chooser --win-menu-group "SICA"
                     --win-upgrade-uuid 6f1c2a1e-4b7d-4c1e-9a55-5ac1ca000001) ;;
  macos)   OPCIONES=(--mac-package-identifier com.acme.sica --mac-package-name SICA) ;;
  linux)   OPCIONES=(--linux-shortcut --linux-menu-group Office --linux-package-name sica) ;;
esac
[ "$TIPO" = app-image ] && OPCIONES=()

jpackage --type "$TIPO" --name SICA --app-version "$VERSION" \
  --vendor "Zona Acme" --description "Sistema Integrado de Control de Acceso" \
  --input target/jpackage/entrada --main-jar sica.jar --main-class com.acme.sica.Launcher \
  --icon "$ICONO" --add-modules "$MODULOS" \
  --jlink-options "--strip-debug --no-man-pages --no-header-files --compress=zip-6" \
  --java-options "-Dfile.encoding=UTF-8" \
  --dest target/dist "${OPCIONES[@]}"

echo ">> Listo:"; ls -1 target/dist
