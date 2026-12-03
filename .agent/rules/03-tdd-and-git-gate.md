---
trigger: always_on
description: Ciclo TDD obligatorio (RED -> GREEN) y compuerta de merge a main.
---

# TDD Obligatorio y Compuerta de Git

1. **Ciclo TDD estricto (RED -> GREEN):**
   - Prohibido modificar o añadir código de producción sin haber escrito primero un test (JUnit 4 o Compose UI Test) que reproduzca el requisito o bug y falle inicialmente (`RED`).
   - Tras implementar el cambio mínimo necesario, ejecutar `./gradlew testDebugUnitTest` (y tests instrumentados cuando aplique) hasta alcanzar `GREEN`.
2. **Compuerta de Merge a `main`:**
   - **Prohibido** ejecutar `git merge` hacia `main` (o pushear a `main`) sin que exista `.agent/artifacts/APPROVAL_DECISION.md` con estado `STATUS: APPROVED`.
   - Si `.agent/artifacts/APPROVAL_DECISION.md` indica `HUMAN_APPROVAL_REQUIRED: YES` o existe `.agent/artifacts/ADR_CONFLICT.md`, el flujo debe detenerse y esperar aprobación explícita del humano.
