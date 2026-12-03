---
name: spec-architect
description: Diseña la especificación funcional, cognitiva y técnica (.agent/artifacts/SPEC.md) antes de cualquier implementación.
model_tier: Gemini 4 Carbon
fallback_model: Claude Opus
---

# Skill: Spec Architect

## Propósito
Convertir un requisito o incidencia en una especificación exacta, segura y 100% compatible con las reglas cognitivas y el stack Android del proyecto, guardándola en `.agent/artifacts/SPEC.md`.

## Entradas Obligatorias
1. Leer todos los archivos de `.agent/brain/*.md`.
2. Leer todas las reglas en `.agent/rules/*.md`.
3. Inspeccionar únicamente los archivos del módulo afectado (`:app` o `:mi-dia`).

## Procedimiento
1. **Validación de Conflictos con el Brain:** Verificar que el requisito no contradiga ningún ADR ni invariante de accesibilidad cognitiva. Si existe contradicción, detenerse y crear `.agent/artifacts/ADR_CONFLICT.md`.
2. **Diseño de Flujo Cognitivo (Paso a Paso):**
   - Máximo **1 decisión por pantalla**.
   - **Cero peticiones técnicas** a la usuaria (sin diálogos de permisos, OTA ni ajustes visibles).
   - Vocabulario cotidiano en español (cumpliendo la lista negra de `02-cognitive-accessibility-invariants.md`).
   - Confirmaciones persistentes (nunca `Toast`/`Snackbar` efímeros) y botones ≥ `60.dp` con separación ≥ `16.dp` + botón explícito de **"Volver"** / **"Inicio"**.
   - Protección anti-doble-pulsación en acciones críticas (medicación, SOS, notas).
3. **Contratos Técnicos:**
   - Definir estado MVVM (`UiState` inmutable + `StateFlow` + eventos unidireccionales).
   - Definir claves de `DataStore Preferences` y modelos `@Serializable` (`kotlinx-serialization-json`), garantizando migración no destructiva.
   - Especificar llamadas de red nativas con `HttpURLConnection` (Immich, Bruno-Sync, Open-Meteo, RSS, Telegram Bot) con timeouts explícitos y degradación elegante sin red.
4. **Plan de Pruebas (TDD):**
   - Listar los tests unitarios (JUnit 4) y Compose UI Tests que `tdd-builder` deberá escribir en fase `RED` antes de tocar código de producción.

## Salida Obligatoria
Escribir `.agent/artifacts/SPEC.md` de forma estructurada y concisa, indicando además si el cambio toca áreas sensibles (`network`, `location`, `datastore`, `ota`) para activar el enrutamiento condicional del Swarm.
