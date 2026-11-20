#!/usr/bin/env sh
# Inicia el portal móvil OPCIONAL (formulario para celulares). Requiere la BD 'sica' cargada.
# Uso: ./scripts/portal-movil.sh [https://xxxx.trycloudflare.com]
set -e
cd "$(dirname "$0")/.."
./mvnw -q -B compile dependency:build-classpath -Dmdep.outputFile=target/runtime-cp.txt -Dmdep.includeScope=runtime
CP="target/classes:$(cat target/runtime-cp.txt)"
if [ -n "$1" ]; then
  exec java -Dsica.gateway.public-url="$1" -cp "$CP" com.acme.sica.gateway.GatewayApp
fi
exec java -cp "$CP" com.acme.sica.gateway.GatewayApp
