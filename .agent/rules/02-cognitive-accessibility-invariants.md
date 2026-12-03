---
trigger: always_on
description: Reglas clínicas innegociables de accesibilidad cognitiva para persona mayor sin conocimientos técnicos, con bradipsiquia y problemas de memoria.
---

# Invariantes de Accesibilidad Cognitiva (Clínicos — Innegociables)

Perfil de la usuaria: persona mayor que **no sabe manejar el móvil**, con **bradipsiquia** (procesamiento lento) y **problemas de memoria**.

1. **Cero peticiones técnicas al usuario (Zero-Admin UI):**
   - **Prohibido** mostrar a la usuaria diálogos de permisos Android, avisos de actualización de la app (`OTA`), pantallas de configuración/ajustes visibles sin bloqueo de cuidador, ni peticiones de contraseña, Wi-Fi o red.
   - Cualquier necesidad técnica (falta de permiso GPS, nueva versión disponible en GitHub Releases, fallo de API de Immich/Bruno-Sync/Open-Meteo/RSS) DEBE silenciarse en la UI de la usuaria, degradar de forma elegante (ej. SOS llama directamente al contacto/112 aunque no haya GPS) y notificarse silenciosamente al cuidador vía **Telegram Bot**.
2. **Lista negra de vocabulario técnico:**
   - **Prohibido** usar en la UI visible para la usuaria palabras como: *actualizar, versión, permiso, configurar, ajustes, sincronizar, red, internet, servidor, cargar, caché, error, aceptar/cancelar*.
   - Usar únicamente lenguaje cotidiano, cálido y tranquilizador en español: *"Sí"*, *"Volver"*, *"Inicio"*, *"Anotado"*, *"Ahora mismo no se ve, prueba luego"*.
3. **Cero dependencia de memoria:**
   - Cada pantalla debe ser **100% autocontenida**: título grande y claro de dónde está, estado actual visible y acción principal inequívoca.
   - Nunca asumir que la usuaria recuerda el paso anterior ni lo que pulsó hace 10 segundos.
4. **Adaptación a bradipsiquia:**
   - **Prohibido** usar `Toast`, `Snackbar` efímeros o mensajes que desaparezcan automáticamente por temporizador. Todo feedback permanece visible hasta interacción o cierre explícito.
   - Velocidad de `TextToSpeech` en español configurada ligeramente pausada (`0.85f` – `0.90f`) y sin solapamientos (`QUEUE_FLUSH` con control de ciclo de vida).
5. **Ergonomía motora y visual:**
   - Botones con altura mínima `60.dp` y separación mínima entre objetivos táctiles de `16.dp`.
   - Tipografía grande, legible y con alto contraste.
   - **Prohibidos** gestos ocultos (*swipe*, *long-press*, doble toque) para la usuaria.
   - Incluir siempre un botón explícito y grande de **"Volver"** o **"Inicio"**.
6. **Protección contra doble pulsación:**
   - Todos los botones críticos (toma de medicación, aviso SOS, enviar nota/aviso) DEBEN tener debounce o bloqueo inmediato tras pulsarse para evitar registros duplicados o llamadas repetidas por pulsación lenta o temblor.
