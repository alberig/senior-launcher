const express = require('express');
const path = require('path');
const crypto = require('crypto');
const { PortalStore } = require('./store');
const { buildAppConfig, buildMiDiaConfig, importPhoneJson } = require('./configBuilder');

const INSECURE_PLACEHOLDERS = ['cambia', 'example', 'default', 'genera-una', 'changeme', 'password'];

function validateSecret(name, value) {
  const s = String(value || '').trim();
  if (s.length < 24) {
    throw new Error(`Secreto inseguro: ${name} debe tener al menos 24 caracteres.`);
  }
  const lower = s.toLowerCase();
  if (INSECURE_PLACEHOLDERS.some((p) => lower.includes(p))) {
    throw new Error(`Secreto inseguro: ${name} contiene un valor de ejemplo por defecto.`);
  }
}

function normalizeRemoteIp(rawIp) {
  const ip = String(rawIp || '').trim();
  return ip.startsWith('::ffff:') ? ip.slice(7) : ip;
}

function isIpTrusted(rawIp, trustedList) {
  if (!trustedList || trustedList.length === 0) return false;
  const ip = normalizeRemoteIp(rawIp);
  return trustedList.some((entry) => {
    if (entry === ip) return true;
    if (entry.endsWith('.') && ip.startsWith(entry)) return true; // prefijo simple ej. "172.16."
    return false;
  });
}

function createApp(options = {}) {
  const dataDir = options.dataDir || process.env.DATA_DIR || path.join(__dirname, '..', 'data', 'portal');
  const apiKey = options.apiKey ?? process.env.PORTAL_API_KEY ?? '';
  const adminPassword = options.adminPassword ?? process.env.PORTAL_ADMIN_PASSWORD ?? '';
  const trustAuthentikHeaders = String(options.trustAuthentikHeaders ?? process.env.AUTHENTIK_TRUST_PROXY ?? 'false').toLowerCase() === 'true';
  const authentikAllowedUsers = String(options.authentikAllowedUsers ?? process.env.AUTHENTIK_ALLOWED_USERS ?? '')
    .split(',')
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean);
  const trustedProxyIps = String(options.trustedProxyIps ?? process.env.TRUSTED_PROXY_IPS ?? '127.0.0.1,::1')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
  const wahaBaseUrl = (options.wahaBaseUrl || process.env.WAHA_BASE_URL || 'http://waha:3000').replace(/\/+$/, '');
  const wahaApiKey = options.wahaApiKey ?? process.env.WAHA_API_KEY ?? '';
  const wahaWebhookSecret = options.wahaWebhookSecret ?? process.env.WAHA_WEBHOOK_SECRET ?? wahaApiKey;
  const wahaSession = options.wahaSession || process.env.WAHA_SESSION || 'default';
  const telegramBotToken = options.telegramBotToken ?? process.env.TELEGRAM_BOT_TOKEN ?? '';
  const telegramChatId = options.telegramChatId ?? process.env.TELEGRAM_CHAT_ID ?? '';
  const enforceStrictSecrets = options.enforceStrictSecrets !== false;

  if (enforceStrictSecrets) {
    validateSecret('PORTAL_API_KEY', apiKey);
    validateSecret('PORTAL_ADMIN_PASSWORD', adminPassword);
    if (wahaApiKey) validateSecret('WAHA_API_KEY', wahaApiKey);
  }

  let wahaOrigin = null;
  try {
    wahaOrigin = new URL(wahaBaseUrl).origin;
  } catch (_) {}

  const store = new PortalStore(dataDir);
  const app = express();
  app.use(express.json({ limit: '15mb' }));

  // Rate limiting simple en memoria contra fuerza bruta (máx. 20 fallos / 15 min por IP)
  const failedAuthByIp = new Map();
  const RATE_LIMIT_MAX = options.rateLimitMax || 20;
  const RATE_LIMIT_WINDOW_MS = options.rateLimitWindowMs || 15 * 60 * 1000;

  function isRateLimited(req) {
    const ip = normalizeRemoteIp(req.socket && req.socket.remoteAddress);
    const now = Date.now();
    const entry = failedAuthByIp.get(ip);
    if (!entry || now - entry.windowStart > RATE_LIMIT_WINDOW_MS) return false;
    return entry.count >= RATE_LIMIT_MAX;
  }

  function recordAuthFailure(req) {
    const ip = normalizeRemoteIp(req.socket && req.socket.remoteAddress);
    const now = Date.now();
    const entry = failedAuthByIp.get(ip);
    if (!entry || now - entry.windowStart > RATE_LIMIT_WINDOW_MS) {
      failedAuthByIp.set(ip, { count: 1, windowStart: now });
    } else {
      entry.count += 1;
    }
  }

  function timingSafeEqualStr(a, b) {
    if (!a || !b) return false;
    const bufA = Buffer.from(String(a));
    const bufB = Buffer.from(String(b));
    if (bufA.length !== bufB.length) return false;
    return crypto.timingSafeEqual(bufA, bufB);
  }

  function requireDeviceApiKey(req, res, next) {
    if (isRateLimited(req)) return res.status(429).json({ error: 'too_many_requests' });
    // Seguridad 3.1b: SOLO cabecera X-API-Key (prohibido query string ?apiKey=)
    const provided = req.header('X-API-Key') || '';
    const deviceId = req.header('X-Device-Id') || req.query.deviceId || 'mama';
    const dev = store.getDevice(deviceId);
    const matchesDeviceKey = dev && dev.apiKey && timingSafeEqualStr(provided, dev.apiKey);
    const matchesGlobalKey = apiKey && timingSafeEqualStr(provided, apiKey);
    if (!matchesDeviceKey && !matchesGlobalKey) {
      recordAuthFailure(req);
      return res.status(401).json({ error: 'unauthorized' });
    }
    return next();
  }

  function resolveAuthentikUser(req) {
    // Seguridad 3.1a: requiere TRUST activo + lista de usuarios no vacía + IP de proxy confiable
    if (!trustAuthentikHeaders) return null;
    if (authentikAllowedUsers.length === 0) return null;
    const remoteIp = req.socket && req.socket.remoteAddress;
    if (!isIpTrusted(remoteIp, trustedProxyIps)) return null;

    const user = (req.header('X-Authentik-Username') || req.header('X-Authentik-Email') || '').trim();
    if (!user) return null;
    if (!authentikAllowedUsers.includes(user.toLowerCase())) return null;
    return user;
  }

  function requireAdminAuth(req, res, next) {
    if (isRateLimited(req)) return res.status(429).json({ error: 'too_many_requests' });
    const akUser = resolveAuthentikUser(req);
    if (akUser) {
      req.adminUser = akUser;
      req.authVia = 'authentik';
      return next();
    }
    const provided = req.header('X-Admin-Password') || '';
    if (!adminPassword || !timingSafeEqualStr(provided, adminPassword)) {
      recordAuthFailure(req);
      return res.status(401).json({ error: 'admin_unauthorized' });
    }
    req.adminUser = 'cuidador';
    req.authVia = 'password';
    return next();
  }

  async function notifyTelegramCaregiver(text) {
    if (!telegramBotToken || !telegramChatId) return;
    try {
      const body = new URLSearchParams({ chat_id: telegramChatId, text }).toString();
      await fetch(`https://api.telegram.org/bot${telegramBotToken}/sendMessage`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body
      });
    } catch (_) {}
  }

  // Salud básica
  app.get('/health', (_req, res) => {
    res.json({ ok: true, service: 'senior-homelab-portal' });
  });

  // ---------------------------------------------------------------------------
  // API Móvil (/api/v1/*) autenticada con X-API-Key + X-Device-Id
  // ---------------------------------------------------------------------------
  function getReqDeviceId(req) {
    return req.header('X-Device-Id') || req.query.deviceId || 'mama';
  }

  app.post('/api/v1/device/heartbeat', requireDeviceApiKey, (req, res) => {
    const deviceId = getReqDeviceId(req);
    res.json(store.recordHeartbeat(deviceId, req.body || {}));
  });

  app.get('/api/v1/config/app', requireDeviceApiKey, (req, res) => {
    const deviceId = getReqDeviceId(req);
    res.json(store.getConfig('app', deviceId));
  });

  app.post('/api/v1/config/app/report', requireDeviceApiKey, (req, res) => {
    const deviceId = getReqDeviceId(req);
    const force = req.query.force === 'true' || Boolean(req.body && req.body.force);
    const configObj = req.body && req.body.config ? req.body.config : req.body;
    if (!configObj || typeof configObj !== 'object') {
      return res.status(400).json({ error: 'invalid_config' });
    }
    const result = store.reportInitialConfigFromDevice('app', configObj, deviceId, force);
    return res.json(result);
  });

  app.get('/api/v1/config/mi-dia', requireDeviceApiKey, (req, res) => {
    const deviceId = getReqDeviceId(req);
    res.json(store.getConfig('mi-dia', deviceId));
  });

  app.post('/api/v1/config/mi-dia/report', requireDeviceApiKey, (req, res) => {
    const deviceId = getReqDeviceId(req);
    const force = req.query.force === 'true' || Boolean(req.body && req.body.force);
    const configObj = req.body && req.body.config ? req.body.config : req.body;
    if (!configObj || typeof configObj !== 'object') {
      return res.status(400).json({ error: 'invalid_config' });
    }
    const result = store.reportInitialConfigFromDevice('mi-dia', configObj, deviceId, force);
    return res.json(result);
  });

  app.get('/api/v1/whatsapp/chats', requireDeviceApiKey, (_req, res) => {
    res.json({ chats: store.listAllowedChats() });
  });

  app.get('/api/v1/whatsapp/chats/:chatId/messages', requireDeviceApiKey, (req, res) => {
    const chatId = decodeURIComponent(req.params.chatId);
    if (!store.isChatAllowed(chatId, chatId.endsWith('@g.us'))) {
      return res.status(403).json({ error: 'chat_not_allowed' });
    }
    const messages = store.getChatMessages(chatId).map((m) => ({
      ...m,
      mediaUrl: m.mediaId ? `/api/v1/whatsapp/media/${encodeURIComponent(m.mediaId)}` : null
    }));
    return res.json({ chatId, messages });
  });

  app.get('/api/v1/whatsapp/media/:mediaId', requireDeviceApiKey, (req, res) => {
    const media = store.readMedia(req.params.mediaId);
    if (!media) return res.status(404).json({ error: 'not_found' });
    res.setHeader('Content-Type', media.mimeType);
    return res.sendFile(path.resolve(media.filePath));
  });

  app.post('/api/v1/whatsapp/chats/:chatId/send', requireDeviceApiKey, async (req, res) => {
    const chatId = decodeURIComponent(req.params.chatId);
    if (!store.isChatAllowed(chatId, chatId.endsWith('@g.us'))) {
      return res.status(403).json({ error: 'chat_not_allowed' });
    }
    const text = String((req.body && req.body.text) || '').trim();
    if (!text) return res.status(400).json({ error: 'empty_text' });

    try {
      const wahaRes = await fetch(`${wahaBaseUrl}/api/sendText`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(wahaApiKey ? { 'X-Api-Key': wahaApiKey } : {})
        },
        body: JSON.stringify({ session: wahaSession, chatId, text })
      });
      if (!wahaRes.ok) {
        return res.status(502).json({ error: 'waha_send_failed' });
      }
      store.recordWhatsAppMessage({
        chatId,
        fromMe: true,
        senderName: 'Yo',
        type: 'text',
        text,
        timestamp: Date.now()
      });
      return res.json({ ok: true });
    } catch (_) {
      return res.status(502).json({ error: 'waha_unreachable' });
    }
  });

  // ---------------------------------------------------------------------------
  // Webhook de WAHA (/webhook/waha) — autenticado + protección SSRF
  // ---------------------------------------------------------------------------
  app.post('/webhook/waha', async (req, res) => {
    if (wahaWebhookSecret) {
      const providedSecret = req.header('X-Webhook-Secret') || req.header('X-Api-Key') || '';
      if (!timingSafeEqualStr(providedSecret, wahaWebhookSecret)) {
        return res.status(401).json({ error: 'webhook_unauthorized' });
      }
    }

    const event = req.body && req.body.event;
    const payload = (req.body && req.body.payload) || {};

    if (event === 'session.status') {
      const status = String(payload.status || '').toUpperCase();
      if (status === 'FAILED' || status === 'STOPPED' || status === 'SCAN_QR_CODE') {
        await notifyTelegramCaregiver(
          `⚠️ Puente WhatsApp (Homelab): la sesión cambió a estado ${status}. Abre el Portal del Cuidador para revisar el QR.`
        );
      }
      return res.json({ ok: true });
    }

    if (event === 'message') {
      const chatId = String(payload.from || payload.chatId || '');
      const isGroup = chatId.endsWith('@g.us');
      const fromMe = Boolean(payload.fromMe);
      const senderName = String(
        (payload._data && payload._data.notifyName) || payload.pushName || chatId.split('@')[0]
      );
      const text = String(payload.body || '');
      const hasMedia = Boolean(payload.hasMedia && payload.media && payload.media.url);

      let type = 'text';
      let mediaId = null;
      let mimeType = null;

      if (hasMedia) {
        mimeType = String(payload.media.mimetype || 'application/octet-stream');
        if (mimeType.startsWith('image/')) type = 'image';
        else if (mimeType.startsWith('video/')) type = 'video';
        else if (mimeType.startsWith('audio/')) type = 'audio';

        // Protección SSRF: solo descargar media si la URL pertenece al origen exacto de WAHA_BASE_URL
        try {
          const mediaUrlObj = new URL(payload.media.url);
          if (wahaOrigin && mediaUrlObj.origin === wahaOrigin) {
            const mediaResp = await fetch(mediaUrlObj.toString(), {
              headers: wahaApiKey ? { 'X-Api-Key': wahaApiKey } : {}
            });
            if (mediaResp.ok) {
              const arrBuf = await mediaResp.arrayBuffer();
              const rawId = `${payload.id || Date.now()}_${type}`;
              mediaId = store.saveMediaBuffer(rawId, Buffer.from(arrBuf), mimeType);
            }
          }
        } catch (_) {}
      }

      const saved = store.recordWhatsAppMessage({
        chatId,
        chatName: senderName,
        isGroup,
        messageId: String(payload.id || `waha_${Date.now()}`),
        fromMe,
        senderName,
        type,
        text,
        mediaId,
        mimeType,
        timestamp: payload.timestamp ? Number(payload.timestamp) * 1000 : Date.now()
      });

      return res.json({ ok: true, accepted: Boolean(saved) });
    }

    return res.json({ ok: true });
  });

  // ---------------------------------------------------------------------------
  // API Admin del Portal Web (/admin/api/*)
  // ---------------------------------------------------------------------------
  app.get('/admin/api/whoami', requireAdminAuth, (req, res) => {
    res.json({ authenticated: true, user: req.adminUser, via: req.authVia });
  });

  app.get('/admin/api/overview', requireAdminAuth, (req, res) => {
    const list = store.listDevices();
    const deviceId = req.query.deviceId || (list[0] && list[0].id) || 'mama';
    const device = store.getDevice(deviceId);
    res.json({
      devices: store.listDevices(),
      activeDevice: device,
      appConfig: device.appConfig,
      miDiaConfig: device.miDiaConfig,
      whatsappSettings: store.getWhatsAppSettings(),
      chats: store.listAllowedChats(),
      deviceApiKey: device.apiKey || apiKey
    });
  });

  app.post('/admin/api/devices/:deviceId/rotate-key', requireAdminAuth, (req, res) => {
    const newKey = store.rotateDeviceApiKey(req.params.deviceId);
    res.json({ deviceId: req.params.deviceId, apiKey: newKey });
  });

  app.post('/admin/api/devices', requireAdminAuth, (req, res) => {
    const { id, label } = req.body || {};
    if (!id || !String(id).trim()) return res.status(400).json({ error: 'missing_device_id' });
    res.json(store.ensureDevice(id, label));
  });

  app.delete('/admin/api/devices/:deviceId', requireAdminAuth, (req, res) => {
    const result = store.deleteDevice(req.params.deviceId);
    if (!result.deleted) {
      return res.status(400).json({ error: result.reason });
    }
    res.json({ ok: true, id: result.id });
  });

  app.put('/admin/api/devices/:deviceId/policy', requireAdminAuth, (req, res) => {
    res.json(store.updateDevicePolicy(req.params.deviceId, req.body || {}));
  });

  app.post('/admin/api/devices/:sourceId/clone-to/:targetId', requireAdminAuth, (req, res) => {
    res.json(store.cloneDeviceConfig(req.params.sourceId, req.params.targetId));
  });

  app.get('/admin/api/devices/:deviceId/backups', requireAdminAuth, (req, res) => {
    res.json({ backups: store.listBackups(req.params.deviceId) });
  });

  app.post('/admin/api/devices/:deviceId/backups', requireAdminAuth, (req, res) => {
    const snap = store.createManualBackup(req.params.deviceId);
    if (!snap) return res.status(500).json({ error: 'backup_failed' });
    res.json({ ok: true, backup: { id: snap.id, createdAt: snap.createdAt, reason: snap.reason } });
  });

  app.post('/admin/api/devices/:deviceId/backups/:backupId/restore', requireAdminAuth, (req, res) => {
    const restored = store.restoreBackup(req.params.deviceId, req.params.backupId);
    if (!restored) return res.status(404).json({ error: 'backup_not_found' });
    res.json({ ok: true, ...restored });
  });

  app.delete('/admin/api/devices/:deviceId/backups/:backupId', requireAdminAuth, (req, res) => {
    const deleted = store.deleteBackup(req.params.deviceId, req.params.backupId);
    if (!deleted) return res.status(404).json({ error: 'backup_not_found' });
    res.json({ ok: true });
  });

  app.put('/admin/api/config/app', requireAdminAuth, (req, res) => {
    const deviceId = req.query.deviceId || (req.body && req.body.deviceId) || 'mama';
    const rawOptions = req.body && req.body.config ? req.body.config : req.body;
    if (!rawOptions || typeof rawOptions !== 'object') {
      return res.status(400).json({ error: 'invalid_config' });
    }
    const existing = store.getConfig('app', deviceId).config || {};
    const builtJson = buildAppConfig(rawOptions, existing);
    res.json(store.saveConfig('app', builtJson, true, deviceId));
  });

  app.put('/admin/api/config/mi-dia', requireAdminAuth, (req, res) => {
    const deviceId = req.query.deviceId || (req.body && req.body.deviceId) || 'mama';
    const rawOptions = req.body && req.body.config ? req.body.config : req.body;
    if (!rawOptions || typeof rawOptions !== 'object') {
      return res.status(400).json({ error: 'invalid_config' });
    }
    const existing = store.getConfig('mi-dia', deviceId).config || {};
    const builtJson = buildMiDiaConfig(rawOptions, existing);
    res.json(store.saveConfig('mi-dia', builtJson, true, deviceId));
  });

  app.post('/admin/api/config/:target/import', requireAdminAuth, (req, res) => {
    const target = req.params.target === 'app' ? 'app' : 'mi-dia';
    const deviceId = req.query.deviceId || (req.body && req.body.deviceId) || 'mama';
    const rawJson = req.body && req.body.rawJson !== undefined ? req.body.rawJson : req.body;
    try {
      const existing = store.getConfig(target, deviceId).config || {};
      const imported = importPhoneJson(target, rawJson, existing);
      return res.json(store.saveConfig(target, imported, true, deviceId));
    } catch (e) {
      return res.status(400).json({ error: 'invalid_import_json', detail: e.message });
    }
  });

  app.post('/admin/api/config/:target/pull', requireAdminAuth, (req, res) => {
    const target = req.params.target === 'app' ? 'app' : 'mi-dia';
    const deviceId = req.query.deviceId || (req.body && req.body.deviceId) || 'mama';
    const pendingPull = store.requestPullFromDevice(deviceId, target);
    res.json({ ok: true, deviceId, target, pendingPull });
  });

  app.put('/admin/api/whatsapp/settings', requireAdminAuth, (req, res) => {
    res.json(store.updateWhatsAppSettings(req.body || {}));
  });

  app.get('/admin/api/waha/status', requireAdminAuth, async (_req, res) => {
    try {
      const resp = await fetch(`${wahaBaseUrl}/api/sessions/${wahaSession}`, {
        headers: wahaApiKey ? { 'X-Api-Key': wahaApiKey } : {}
      });
      if (!resp.ok) return res.json({ status: 'OFFLINE' });
      const data = await resp.json();
      return res.json({ status: data.status || 'UNKNOWN', me: data.me || null });
    } catch (_) {
      return res.json({ status: 'UNREACHABLE' });
    }
  });

  app.get('/admin/api/waha/qr', requireAdminAuth, async (_req, res) => {
    try {
      const resp = await fetch(`${wahaBaseUrl}/api/${wahaSession}/auth/qr`, {
        headers: wahaApiKey ? { 'X-Api-Key': wahaApiKey } : {}
      });
      if (!resp.ok) return res.status(404).json({ error: 'qr_unavailable' });
      const buf = Buffer.from(await resp.arrayBuffer());
      res.setHeader('Content-Type', resp.headers.get('content-type') || 'image/png');
      return res.send(buf);
    } catch (_) {
      return res.status(502).json({ error: 'waha_unreachable' });
    }
  });

  // Servir Portal Web del Cuidador
  app.use(express.static(path.join(__dirname, '..', 'public')));

  return { app, store };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 8090);
  const { app } = createApp();
  app.listen(port, () => {
    console.log(`Portal del Cuidador escuchando en puerto ${port}`);
  });
}

module.exports = { createApp, validateSecret };
