---
name: rev-cognitive-ux
description: Revisor funcional estricto de accesibilidad cognitiva para persona mayor sin conocimientos técnicos, con bradipsiquia y problemas de memoria.
model_tier: Gemini 4 Neon
fallback_model: Claude Sonnet
---

# Skill: Revisor Funcional de Accesibilidad Cognitiva

## Propósito
Auditar el `git diff`, `strings.xml`, composables y capturas/tests de UI para garantizar que una persona mayor que **no sabe manejar el móvil**, con **bradipsiquia** y **problemas de memoria**, pueda usar la app sin miedo, sin confusión y sin ayuda técnica.

## Checklist de Auditoría (Bloqueo Inmediato si Falla)
1. **Zero-Admin UI:** ¿Se le pide a la usuaria actualizar algo, dar un permiso Android, abrir ajustes o entender algún término técnico? -> **BLOQUEO INMEDIATO**.
2. **Vocabulario Prohibido:** Buscar en `strings.xml` y literales Compose palabras de la lista negra (*actualizar, versión, permiso, configurar, ajustes, sincronizar, red, internet, servidor, cargar, caché, error, aceptar/cancelar*).
3. **Comprensión Instantánea sin Memoria:** ¿Cada pantalla explica claramente dónde está, cuál es el estado actual y qué hace el botón principal sin depender de recordar el paso anterior?
4. **Bradipsiquia y Ergonomía:**
   - ¿Hay botones con altura < `60.dp` o separación < `16.dp`?
   - ¿Existen `Toast`, `Snackbar` efímeros o mensajes que desaparezcan solos?
   - ¿Hay gestos ocultos (*swipe*, *long-press*, doble toque)?
   - ¿Falta botón grande y explícito de **"Volver"** o **"Inicio"**?
   - ¿Falta protección anti-doble-pulsación en medicación, SOS o envío de notas?
5. **Lectura Hablada (`TextToSpeech`):** ¿Está configurada en español pausado (`0.85f`–`0.90f`) y libre de solapamientos?

## Regla de Contradicción con el Brain
Si para resolver un bug grave detectado en la auditoría fuera obligatorio romper una regla cognitiva o ADR de `.agent/brain/`, emitir `STATUS: ADR_CONFLICT_ESCALATION` y crear `.agent/artifacts/ADR_CONFLICT.md` sin intentar negociar la regla.

## Salida Obligatoria
Generar `.agent/artifacts/REV_COGNITIVE.md` con cabecera:
`STATUS: APPROVED | CHANGES_REQUESTED | ADR_CONFLICT_ESCALATION`
seguido de hallazgos concretos por archivo/línea.
