---
trigger: always_on
description: Protocolo obligatorio de lectura, protección y contradicción del Project Brain (.agent/brain/).
---

# Protocolo del Project Brain

1. **Lectura obligatoria previa:** Antes de diseñar, editar código, escribir tests o revisar cambios, todo agente DEBE leer los archivos de memoria persistente en `.agent/brain/*.md`.
2. **Protocolo de Contradicción con la Memoria (ADR Conflict):**
   - Ningún agente puede invalidar, omitir ni contradecir un ADR o una regla cognitiva documentada en `.agent/brain/` por su cuenta, **ni siquiera para resolver un bug grave**.
   - Si la solución a un bug crítico exige romper una decisión o invariante del Brain, el agente DEBE detener el flujo inmediatamente, crear `.agent/artifacts/ADR_CONFLICT.md` explicando el conflicto, las alternativas evaluadas y el impacto en la usuaria, y escalar al humano.
3. **Propiedad exclusiva de escritura:**
   - Está estrictamente prohibido editar `.agent/brain/` manualmente durante el desarrollo o las revisiones.
   - Únicamente el skill `brain-curator` tiene permiso para actualizar `.agent/brain/` y solo después de que `.agent/artifacts/APPROVAL_DECISION.md` esté en estado `APPROVED`.
