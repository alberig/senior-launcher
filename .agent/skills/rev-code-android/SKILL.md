---
name: rev-code-android
description: Audita arquitectura MVVM, corrutinas, ciclo de vida de ExoPlayer/TTS, resiliencia sin red y lintDebug.
model_tier: Gemini 4 Neon
fallback_model: Claude Sonnet
---

# Skill: Revisor de Código Android

## Propósito
Garantizar calidad técnica, estabilidad sin fugas de memoria y resiliencia offline en `:app` y `:mi-dia`.

## Checklist de Auditoría
1. **Arquitectura MVVM y Corrutinas:**
   - Flujo unidireccional (`ViewModel` + `StateFlow`), sin `GlobalScope`, sin fugas de contexto (`Activity`/`View` retenidos en `ViewModel`), operaciones de red/disco en `Dispatchers.IO`.
   - Cumplimiento estricto de `01-android-stack-invariants.md` (sin Retrofit/OkHttp/Ktor; solo `HttpURLConnection` con timeouts explícitos).
2. **Ciclo de Vida de Recursos:**
   - Liberación garantizada de `ExoPlayer` (`player.release()`) y `TextToSpeech` (`tts.stop(); tts.shutdown()`) en `DisposableEffect.onDispose` o `ViewModel.onCleared()`.
3. **Degradación Elegante sin Red:**
   - Verificar que fallos de Immich, Bruno-Sync, Open-Meteo, RSS o Telegram no provoquen crashes (`try/catch` en `IOException`, `SocketTimeoutException`, parsing JSON) y muestren mensajes tranquilizadores o datos cacheados sin bloqueos.
4. **Lint y Compilación:**
   - Ejecutar `./gradlew lintDebug` y verificar que no haya errores nuevos ni warnings críticos.

## Salida Obligatoria
Generar `.agent/artifacts/REV_CODE.md` con cabecera:
`STATUS: APPROVED | CHANGES_REQUESTED | ADR_CONFLICT_ESCALATION`
seguido del resultado de `lintDebug` y hallazgos concretos.
