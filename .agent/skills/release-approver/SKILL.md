---
name: release-approver
description: Evalúa reportes de tests y revisores para emitir APPROVAL_DECISION.md; autónomo por defecto, escala al humano solo en conflictos ADR o cambios drásticos.
model_tier: Gemini 4 Neon
fallback_model: Claude Sonnet
---

# Skill: Release Approver

## Propósito
Consolidar `.agent/artifacts/TEST_REPORT.md` y todos los reportes `.agent/artifacts/REV_*.md` para emitir la decisión final en `.agent/artifacts/APPROVAL_DECISION.md`.

## Política de Autonomía
- Por defecto opera en modo autónomo: **`HUMAN_APPROVAL_REQUIRED: NO`**.
- **ÚNICAMENTE** marcar `HUMAN_APPROVAL_REQUIRED: YES` (y detener el flujo esperando confirmación humana) si se cumple alguna de estas condiciones:
  1. Existe `.agent/artifacts/ADR_CONFLICT.md` o algún revisor emitió `ADR_CONFLICT_ESCALATION`.
  2. Hay una decisión de diseño o UX abierta sin resolver.
  3. **Cambio drástico:**
     - Migración destructiva o renombrado de claves en `DataStore` (riesgo de borrar medicación, contactos o configuración del cuidador).
     - Cambios en el flujo de emergencia **SOS** o permisos/uso de **ubicación**.
     - Cambios en el mecanismo de actualización **OTA** (`FileProvider`, descarga o instalación de APK).
     - Magnitud del diff superior a **800 líneas** o más de **15 archivos** modificados.

## Salida Obligatoria
Escribir `.agent/artifacts/APPROVAL_DECISION.md` con:
- `STATUS: APPROVED | REJECTED | BLOCKED_HUMAN`
- `HUMAN_APPROVAL_REQUIRED: YES | NO`
- Resumen de evidencias (`TEST_REPORT`, `REV_COGNITIVE`, `REV_CODE`, `REV_SEC` si aplica) y métricas de `git diff --stat`.
