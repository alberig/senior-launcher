---
name: brain-curator
description: Actualiza de forma ultra-compacta el Project Brain (.agent/brain/) únicamente tras aprobarse el release.
model_tier: Gemini 4 Neon
fallback_model: Claude Sonnet
---

# Skill: Brain Curator

## Propósito
Mantener sincronizada y concisa la memoria persistente del repositorio en `.agent/brain/` después de que `.agent/artifacts/APPROVAL_DECISION.md` confirme `STATUS: APPROVED`.

## Precondición Obligatoria
Verificar que `.agent/artifacts/APPROVAL_DECISION.md` contiene `STATUS: APPROVED` y `HUMAN_APPROVAL_REQUIRED: NO` (o aprobación humana explícita registrada). Si no, abortar inmediatamente.

## Procedimiento
1. Revisar `SPEC.md`, `git diff --stat` y los reportes `REV_*.md`.
2. Actualizar de forma **ultra-compacta** (solo hechos nuevos, sin ruido ni duplicados):
   - `.agent/brain/01-architecture-and-modules.md`: nuevos componentes, flujos, claves DataStore o integraciones en `:app` / `:mi-dia`.
   - `.agent/brain/02-adr-log.md`: nuevas decisiones arquitectónicas o cognitivas adoptadas.
   - `.agent/brain/03-known-gotchas.md`: nuevos errores sutiles, trampas de dispositivos Samsung/Android o soluciones aprendidas.
3. No modificar `00-project-overview.md` salvo cambio estructural del producto.
4. Dejar los cambios listos para que el orquestador realice el commit de memoria antes del merge a `main`.
