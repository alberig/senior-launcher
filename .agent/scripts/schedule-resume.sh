#!/usr/bin/env bash
# ==============================================================================
# schedule-resume.sh — Reanudación desatendida para AI Software Factory
# ==============================================================================
# Uso:
#   .agent/scripts/schedule-resume.sh [MINUTOS_ESPERA] [FASE_ACTUAL] [TAREA] [FASES_COMPLETADAS_CSV]
#
# Ejemplo:
#   .agent/scripts/schedule-resume.sh 305 "tdd-builder" "Añadir recordatorio de medicación" "spec-architect"
# ==============================================================================

set -euo pipefail

WAIT_MINUTES="${1:-305}"
CURRENT_PHASE="${2:-unknown}"
TASK_DESC="${3:-unattended-resume}"
COMPLETED_CSV="${4:-}"

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ARTIFACTS_DIR="${REPO_ROOT}/.agent/artifacts"
STATE_FILE="${ARTIFACTS_DIR}/STATE.json"
LOG_FILE="${ARTIFACTS_DIR}/resume-scheduler.log"

mkdir -p "${ARTIFACTS_DIR}/screenshots"

BRANCH="$(git -C "${REPO_ROOT}" rev-parse --abbrev-ref HEAD 2>/dev/null || echo "unknown")"
WAIT_SECONDS=$(( WAIT_MINUTES * 60 ))

# Calcular retry_after en zona horaria Europe/Madrid (ISO-8601)
if date -d "+${WAIT_MINUTES} minutes" +"%Y-%m-%dT%H:%M:%S%z" >/dev/null 2>&1; then
  RETRY_AFTER="$(TZ="Europe/Madrid" date -d "+${WAIT_MINUTES} minutes" +"%Y-%m-%dT%H:%M:%S%z")"
  NOW_MADRID="$(TZ="Europe/Madrid" date +"%Y-%m-%dT%H:%M:%S%z")"
else
  # macOS / BSD date fallback
  RETRY_AFTER="$(TZ="Europe/Madrid" date -v+"${WAIT_MINUTES}"M +"%Y-%m-%dT%H:%M:%S%z" 2>/dev/null || date +"%Y-%m-%dT%H:%M:%S%z")"
  NOW_MADRID="$(TZ="Europe/Madrid" date +"%Y-%m-%dT%H:%M:%S%z" 2>/dev/null || date +"%Y-%m-%dT%H:%M:%S%z")"
fi

# Convertir CSV de fases completadas a array JSON
COMPLETED_JSON="[]"
if [[ -n "${COMPLETED_CSV}" ]]; then
  IFS=',' read -r -a PHASES_ARR <<< "${COMPLETED_CSV}"
  ITEMS=""
  for p in "${PHASES_ARR[@]}"; do
    p_trimmed="$(echo "${p}" | xargs)"
    if [[ -n "${p_trimmed}" ]]; then
      ITEMS="${ITEMS}\"${p_trimmed}\","
    fi
  done
  ITEMS="${ITEMS%,}"
  COMPLETED_JSON="[${ITEMS}]"
fi

# Escapar comillas dobles en TASK_DESC
TASK_ESCAPED="${TASK_DESC//\"/\\\"}"

# 1. Escribir STATE.json
cat > "${STATE_FILE}" <<EOF
{
  "branch": "${BRANCH}",
  "task": "${TASK_ESCAPED}",
  "current_phase": "${CURRENT_PHASE}",
  "completed_phases": ${COMPLETED_JSON},
  "retry_after": "${RETRY_AFTER}",
  "wait_minutes": ${WAIT_MINUTES},
  "updated_at": "${NOW_MADRID}",
  "workspace": "${REPO_ROOT}"
}
EOF

echo "[${NOW_MADRID}] STATE.json actualizado (branch=${BRANCH}, phase=${CURRENT_PHASE}, retry_after=${RETRY_AFTER})" >> "${LOG_FILE}"

# Comando de reanudación (Antigravity CLI o marcador de ejecución)
RESUME_CMD="cd \"${REPO_ROOT}\" && echo \"[\$(TZ=Europe/Madrid date +%Y-%m-%dT%H:%M:%S%z)] Lanzando /ai-factory --resume\" >> \"${LOG_FILE}\" && (command -v agy >/dev/null 2>&1 && agy run \"/ai-factory --resume\" || echo \"[WARN] CLI 'agy' no encontrado en PATH; ejecutar '/ai-factory --resume' manualmente en el workspace.\" >> \"${LOG_FILE}\")"

# 2. Programar tarea diferida según el sistema operativo disponible
if command -v at >/dev/null 2>&1; then
  echo "${RESUME_CMD}" | at "now + ${WAIT_MINUTES} minutes" 2>>"${LOG_FILE}" || true
  SCHEDULER_USED="at"
elif [[ "$(uname -s)" == "Darwin" ]] && command -v launchctl >/dev/null 2>&1; then
  PLIST_ID="com.seniorlauncher.aifactory.resume"
  PLIST_PATH="${HOME}/Library/LaunchAgents/${PLIST_ID}.plist"
  mkdir -p "${HOME}/Library/LaunchAgents"
  TARGET_HOUR="$(TZ="Europe/Madrid" date -v+"${WAIT_MINUTES}"M +"%H" | sed 's/^0//')"
  TARGET_MIN="$(TZ="Europe/Madrid" date -v+"${WAIT_MINUTES}"M +"%M" | sed 's/^0//')"
  cat > "${PLIST_PATH}" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>Label</key><string>${PLIST_ID}</string>
  <key>ProgramArguments</key>
  <array>
    <string>/bin/bash</string>
    <string>-lc</string>
    <string>${RESUME_CMD}</string>
  </array>
  <key>StartCalendarInterval</key>
  <dict>
    <key>Hour</key><integer>${TARGET_HOUR:-0}</integer>
    <key>Minute</key><integer>${TARGET_MIN:-0}</integer>
  </dict>
  <key>RunAtLoad</key><false/>
</dict>
</plist>
PLIST
  launchctl unload "${PLIST_PATH}" >/dev/null 2>&1 || true
  launchctl load "${PLIST_PATH}" 2>>"${LOG_FILE}" || true
  SCHEDULER_USED="launchd"
else
  # Fallback universal (Linux/macOS/Git Bash en Windows)
  nohup bash -c "sleep ${WAIT_SECONDS} && ${RESUME_CMD}" >/dev/null 2>&1 &
  SCHEDULER_USED="nohup-sleep (pid=$!)"
fi

echo "[${NOW_MADRID}] Reanudación programada mediante '${SCHEDULER_USED}' en ${WAIT_MINUTES} min (${RETRY_AFTER})." >> "${LOG_FILE}"
echo "Reanudación programada mediante ${SCHEDULER_USED} para ${RETRY_AFTER}. Log: ${LOG_FILE}"
