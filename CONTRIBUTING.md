# Guía de contribución

## Flujo de ramas (Git Flow)
| Rama | Propósito |
|---|---|
| `main` | Solo versiones liberadas (tags `vX.Y.Z`). |
| `develop` | Integración continua de features. |
| `feature/<nombre>` | Una funcionalidad. Sale de `develop` y vuelve a `develop` con `--no-ff`. |
| `release/<versión>` | Estabilización previa a una entrega. Se fusiona en `main` y `develop`. |
| `hotfix/<nombre>` | Corrección urgente sobre `main`. Se fusiona en `main` y `develop`. |

## Conventional Commits
```
<tipo>(<alcance>): <descripción en imperativo>
```
Tipos: `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore`, `revert`.

Ejemplos:
- `feat(acceso): cerrar automáticamente visitas con salida olvidada`
- `fix(auth): registrar intento fallido cuando el usuario está inactivo`

Activa el hook de validación una vez por clon:
```bash
git config core.hooksPath .githooks
```
