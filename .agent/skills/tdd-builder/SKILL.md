---
name: tdd-builder
description: Implementa la especificación siguiendo TDD estricto (RED -> GREEN) y MVVM unidireccional en Android/Compose.
model_tier: Gemini 4 Hydrogen
fallback_model: Claude Sonnet
---

# Skill: TDD Builder

## Propósito
Implementar exactamente lo definido en `.agent/artifacts/SPEC.md` siguiendo TDD estricto (`RED -> GREEN`), respetando las invariantes del stack Android y de accesibilidad cognitiva.

## Entradas Obligatorias
1. `.agent/artifacts/SPEC.md`.
2. `.agent/brain/*.md` y `.agent/rules/*.md`.
3. En caso de iteración por rechazo de revisores: leer `.agent/artifacts/REV_*.md`.

## Procedimiento
1. **Fase RED:** Escribir primero los tests unitarios (JUnit 4) y/o Compose UI Tests definidos en `SPEC.md`. Ejecutar `./gradlew testDebugUnitTest` y confirmar que los nuevos tests fallan por la razón esperada.
2. **Fase GREEN:** Implementar el código mínimo limpio siguiendo:
   - MVVM unidireccional (`ViewModel` + `StateFlow` + `viewModelScope`).
   - Sin librerías HTTP externas (`HttpURLConnection` con timeouts en `Dispatchers.IO`).
   - Ergonomía cognitiva: botones ≥ `60.dp`, separación ≥ `16.dp`, debounce en botones críticos, `TextToSpeech` a `0.85f`–`0.90f`, cero `Toast`/`Snackbar` efímeros, cero vocabulario técnico.
   - Si corregir un bug exige contradecir `.agent/brain/`, **detenerse** y crear `.agent/artifacts/ADR_CONFLICT.md`.
3. **Verificación:** Ejecutar `./gradlew testDebugUnitTest` hasta que toda la suite pase en `GREEN`.

## Salida Obligatoria
Guardar un resumen compacto (**máximo 30 líneas**) en `.agent/artifacts/TEST_REPORT.md` con:
- Comando ejecutado y resultado (`PASS` / `FAIL`).
- Lista de tests nuevos y modificados.
- Archivos de producción tocados.
