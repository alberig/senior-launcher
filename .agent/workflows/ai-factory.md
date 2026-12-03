---
description: Orquestador Swarm de la AI Software Factory para Senior Launcher (:app y :mi-dia) con Model Routing, Checkpoints, Auto-Resume y Deploy OTA.
---

# Workflow `/ai-factory`

Orquesta el ciclo completo de ingeniería agéntica desde especificación hasta despliegue OTA + aviso Telegram al cuidador, respetando todas las reglas de `.agent/rules/` y la memoria de `.agent/brain/`.

## 1. Enrutamiento de Modelos y Fallback Automático

| Fase / Skill | Modelo Primario | Fallback Automático |
|---|---|---|
| Orquestador `/ai-factory` | `Gemini 4 Neon` | `Claude Sonnet` |
| `spec-architect` | `Gemini 4 Carbon` | `Claude Opus` |
| `tdd-builder` | `Gemini 4 Hydrogen` | `Claude Sonnet` |
| `rev-cognitive-ux` | `Gemini 4 Neon` | `Claude Sonnet` |
| `rev-security-privacy` | `Gemini 4 Neon` | `Claude Sonnet` |
| `rev-code-android` | `Gemini 4 Neon` | `Claude Sonnet` |
| `release-approver` | `Gemini 4 Neon` | `Claude Sonnet` |
| `brain-curator` | `Gemini 4 Neon` | `Claude Sonnet` |
| `release-deployer` | `Gemini 4 Neon` | `Claude Sonnet` |

## 2. Checkpoints (`STATE.json`) y Auto-Resume (`--resume`)

- Al iniciar cada fase, actualizar `.agent/artifacts/STATE.json` con `branch`, `task`, `current_phase`, `completed_phases` y `updated_at` (`Europe/Madrid`).
- **Modo `--resume`:** Si se invoca `/ai-factory --resume`, leer `.agent/artifacts/STATE.json`, verificar la rama actual y retomar exactamente desde `current_phase` sin repetir las fases en `completed_phases`.
- **Agotamiento de Cuota:** Si en cualquier fase se agota la cuota tanto del modelo primario como de su fallback:
  1. Extraer los minutos de espera indicados por el error (o usar `305` por defecto = 5h 05m).
  2. Ejecutar:
     ```bash
     .agent/scripts/schedule-resume.sh <minutos> "<current_phase>" "<task>" "<completed_phases_csv>"
     ```
  3. Detener limpiamente la ejecución actual; el planificador reanudará `/ai-factory --resume` automáticamente.

## 3. Fases de Ejecución

### Fase 0: Preparación y Lectura de Memoria
1. Leer `.agent/brain/*.md` y `.agent/rules/*.md`.
2. Si no es `--resume`, crear una rama de trabajo desde `main` (`feat/...` o `fix/...`) e inicializar `.agent/artifacts/STATE.json`.

### Fase 1: Especificación (`spec-architect`)
- Ejecutar el skill `spec-architect` (`Gemini 4 Carbon` -> `Claude Opus`).
- Produce `.agent/artifacts/SPEC.md`.
- Si genera `.agent/artifacts/ADR_CONFLICT.md`, **detener y escalar al humano**.

### Fase 2: Construcción TDD (`tdd-builder`)
- Ejecutar el skill `tdd-builder` (`Gemini 4 Hydrogen` -> `Claude Sonnet`).
- Ciclo estricto `RED -> GREEN` con `./gradlew testDebugUnitTest`.
- Produce `.agent/artifacts/TEST_REPORT.md` (máx. 30 líneas).
- Si genera `.agent/artifacts/ADR_CONFLICT.md`, **detener y escalar al humano**.

### Fase 3: Swarm de Revisión Condicional en Paralelo
Lanzar en paralelo (todos con `Gemini 4 Neon` -> `Claude Sonnet`):
- **Siempre:** `rev-cognitive-ux` -> `.agent/artifacts/REV_COGNITIVE.md`
- **Siempre:** `rev-code-android` -> `.agent/artifacts/REV_CODE.md`
- **Condicional:** `rev-security-privacy` -> `.agent/artifacts/REV_SEC.md` **si** el diff o `SPEC.md` toca integraciones de red (`Immich`, `Bruno-Sync`, `Telegram`, `GitHub OTA`), `Location`, `DataStore` o `AndroidManifest.xml`.

**Evaluación del Swarm:**
- Si cualquier revisor emite `STATUS: ADR_CONFLICT_ESCALATION` o crea `.agent/artifacts/ADR_CONFLICT.md`: **detener y escalar al humano**.
- Si cualquier revisor emite `STATUS: CHANGES_REQUESTED`: volver a **Fase 2 (`tdd-builder`)** pasando los hallazgos de `REV_*.md` (máximo 3 ciclos antes de escalar al humano).

### Fase 4: Aprobación (`release-approver`)
- Ejecutar `release-approver` (`Gemini 4 Neon` -> `Claude Sonnet`).
- Produce `.agent/artifacts/APPROVAL_DECISION.md`.
- Si `HUMAN_APPROVAL_REQUIRED: YES` o `STATUS != APPROVED`: **detener y presentar resumen al humano** esperando confirmación explícita.

### Fase 5: Cierre Completo (Memoria -> Merge -> Deploy OTA)
Solo si `APPROVAL_DECISION.md` está en `STATUS: APPROVED`:
1. **Curación de Memoria:** Ejecutar `brain-curator` (`Gemini 4 Neon` -> `Claude Sonnet`) para actualizar `.agent/brain/01-architecture-and-modules.md`, `02-adr-log.md` y `03-known-gotchas.md`.
2. **Commit del Brain:** Hacer commit de `.agent/brain/` en la rama actual.
3. **Merge a `main`:** Cambiar a `main` y ejecutar `git merge --no-ff <rama>`.
4. **Despliegue OTA:** Ejecutar `release-deployer` (`Gemini 4 Neon` -> `Claude Sonnet`) para compilar `./gradlew assembleRelease` (`:app` y `:mi-dia`), publicar en GitHub Releases (`gh release create`) y notificar silenciosamente al cuidador por **Telegram Bot**.
5. Marcar `STATE.json` como `completed`.
