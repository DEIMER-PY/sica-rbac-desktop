#!/usr/bin/env bash
# Carga schema.sql, data.sql y grants.sql en un contenedor MySQL existente.
# Uso: ./scripts/db-load.sh [contenedor] [password_root]
# Por defecto usa el contenedor del curso: jardineria-mysql / password
set -euo pipefail
CONTAINER="${1:-jardineria-mysql}"
ROOT_PASS="${2:-password}"
DIR="$(cd "$(dirname "$0")/../db" && pwd)"

for f in schema data grants; do
  echo ">> Ejecutando $f.sql en $CONTAINER"
  docker exec -i "$CONTAINER" mysql --default-character-set=utf8mb4 -uroot -p"$ROOT_PASS" < "$DIR/$f.sql"
done
echo "OK: base de datos 'sica' lista."
