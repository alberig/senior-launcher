const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

class PortalStore {
  constructor(dataDir) {
    this.dataDir = dataDir;
    this.mediaDir = path.join(dataDir, 'media');
    fs.mkdirSync(this.mediaDir, { recursive: true });
    this.stateFile = path.join(dataDir, 'portal_state.json');
    this.state = this._load();
  }

  _generateApiKey() {
    return crypto.randomBytes(20).toString('hex');
  }

  _defaultDevice(id, label = null) {
    return {
      id,
      label: label || (id === 'mama' ? 'Móvil de Mamá' : id),
      apiKey: this._generateApiKey(),
      updateChannel: id === 'pruebas' ? 'beta' : 'stable',
      targetReleaseTag: '',
      appConfig: { revision: 0, updatedAt: null, config: null },
      miDiaConfig: { revision: 0, updatedAt: null, config: null },
      telemetry: {
        appVersion: '',
        appVersionCode: 0,
        miDiaVersion: '',
        miDiaVersionCode: 0,
        isDeviceOwner: false,
        batteryPercent: null,
        isCharging: null,
        networkType: '',
        deviceModel: '',
        androidVersion: '',
        permissions: null,
        lastHeartbeatAt: null,
        lastSeenApp: null,
        lastSeenMiDia: null
      },
      policy: {
        hideOfficialWhatsApp: false,
        silentOtaEnabled: true,
        osUpdateWindowStartHour: 2,
        osUpdateWindowEndHour: 5
      },
      pendingPull: {
        app: false,
        miDia: false
      }
    };
  }

  _defaultState() {
    return {
      devices: {
        mama: this._defaultDevice('mama', 'Móvil de Mamá')
      },
      whatsapp: {
        allowGroups: false,
        allowedChatIds: [],
        chats: {},
        messages: {}
      }
    };
  }

  _normalizeDeviceId(rawId) {
    const clean = String(rawId || 'mama')
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9_-]/g, '');
    return clean || 'mama';
  }

  _load() {
    try {
      if (fs.existsSync(this.stateFile)) {
        const parsed = JSON.parse(fs.readFileSync(this.stateFile, 'utf8'));
        const base = this._defaultState();
        // Migración automática no destructiva desde formato v1 (single-device)
        if (!parsed.devices && (parsed.appConfig || parsed.miDiaConfig)) {
          base.devices.mama.appConfig = parsed.appConfig || base.devices.mama.appConfig;
          base.devices.mama.miDiaConfig = parsed.miDiaConfig || base.devices.mama.miDiaConfig;
          if (parsed.whatsapp) base.whatsapp = Object.assign(base.whatsapp, parsed.whatsapp);
          return base;
        }
        return Object.assign(base, parsed);
      }
    } catch (_) {
      // Fallback al estado por defecto
    }
    return this._defaultState();
  }

  _save() {
    fs.writeFileSync(this.stateFile, JSON.stringify(this.state, null, 2), 'utf8');
  }

  ensureDevice(rawId, label = null) {
    const id = this._normalizeDeviceId(rawId);
    if (!this.state.devices[id]) {
      this.state.devices[id] = this._defaultDevice(id, label || id);
      this._save();
    } else {
      let changed = false;
      if (!this.state.devices[id].apiKey) {
        this.state.devices[id].apiKey = this._generateApiKey();
        changed = true;
      }
      if (label && label.trim() && this.state.devices[id].label !== label.trim()) {
        this.state.devices[id].label = label.trim();
        changed = true;
      }
      if (changed) this._save();
    }
    return this.state.devices[id];
  }

  rotateDeviceApiKey(rawId) {
    const dev = this.ensureDevice(rawId);
    dev.apiKey = this._generateApiKey();
    this._save();
    return dev.apiKey;
  }

  listDevices() {
    return Object.values(this.state.devices);
  }

  getDevice(rawId) {
    return this.ensureDevice(rawId);
  }

  getConfig(target, deviceId = 'mama') {
    const dev = this.ensureDevice(deviceId);
    return target === 'app' ? dev.appConfig : dev.miDiaConfig;
  }

  saveConfig(target, configObj, incrementRevision = true, deviceId = 'mama') {
    const dev = this.ensureDevice(deviceId);
    const slot = target === 'app' ? dev.appConfig : dev.miDiaConfig;
    const nextRevision = incrementRevision ? (slot.revision || 0) + 1 : Math.max(slot.revision || 0, 1);
    const updated = {
      revision: nextRevision,
      updatedAt: new Date().toISOString(),
      config: configObj
    };
    if (target === 'app') {
      dev.appConfig = updated;
    } else {
      dev.miDiaConfig = updated;
    }
    this._save();
    this._createBackup(dev.id, `save-${target}`);
    return updated;
  }

  _backupDir(deviceId) {
    const safeId = String(deviceId || 'mama').replace(/[^a-zA-Z0-9_-]/g, '_');
    return path.join(this.dataDir, 'backups', safeId);
  }

  _createBackup(deviceId, reason = 'auto') {
    try {
      const dev = this.ensureDevice(deviceId);
      const dir = this._backupDir(dev.id);
      fs.mkdirSync(dir, { recursive: true });
      const ts = new Date().toISOString().replace(/[:.]/g, '-');
      const id = `${ts}_${reason}`;
      const snapshot = {
        id,
        deviceId: dev.id,
        deviceName: dev.name,
        createdAt: new Date().toISOString(),
        reason,
        appConfig: dev.appConfig,
        miDiaConfig: dev.miDiaConfig
      };
      fs.writeFileSync(path.join(dir, `${id}.json`), JSON.stringify(snapshot, null, 2), 'utf8');
      const files = fs.readdirSync(dir).filter((f) => f.endsWith('.json')).sort().reverse();
      for (const old of files.slice(30)) {
        try { fs.unlinkSync(path.join(dir, old)); } catch (_) {}
      }
      return snapshot;
    } catch (_) {
      return null;
    }
  }

  createManualBackup(deviceId) {
    return this._createBackup(deviceId, 'manual');
  }

  listBackups(deviceId) {
    const dir = this._backupDir(deviceId);
    if (!fs.existsSync(dir)) return [];
    const files = fs.readdirSync(dir).filter((f) => f.endsWith('.json')).sort().reverse();
    return files.map((f) => {
      try {
        const raw = JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8'));
        return {
          id: raw.id || f.replace(/\.json$/, ''),
          createdAt: raw.createdAt || '',
          reason: raw.reason || 'auto',
          appRevision: raw.appConfig?.revision || 0,
          miDiaRevision: raw.miDiaConfig?.revision || 0
        };
      } catch (_) {
        return null;
      }
    }).filter(Boolean);
  }

  restoreBackup(deviceId, backupId) {
    const safeBackupId = String(backupId || '').replace(/[^a-zA-Z0-9_-]/g, '');
    if (!safeBackupId) return null;
    const filePath = path.join(this._backupDir(deviceId), `${safeBackupId}.json`);
    if (!fs.existsSync(filePath)) return null;
    const snapshot = JSON.parse(fs.readFileSync(filePath, 'utf8'));
    const dev = this.ensureDevice(deviceId);
    this._createBackup(dev.id, 'pre-restore');
    if (snapshot.appConfig && snapshot.appConfig.config) {
      dev.appConfig = {
        revision: (dev.appConfig?.revision || 0) + 1,
        updatedAt: new Date().toISOString(),
        config: snapshot.appConfig.config
      };
    }
    if (snapshot.miDiaConfig && snapshot.miDiaConfig.config) {
      dev.miDiaConfig = {
        revision: (dev.miDiaConfig?.revision || 0) + 1,
        updatedAt: new Date().toISOString(),
        config: snapshot.miDiaConfig.config
      };
    }
    this._save();
    this._createBackup(dev.id, 'restored');
    return {
      appConfig: dev.appConfig,
      miDiaConfig: dev.miDiaConfig
    };
  }

  deleteBackup(deviceId, backupId) {
    const safeBackupId = String(backupId || '').replace(/[^a-zA-Z0-9_-]/g, '');
    if (!safeBackupId) return false;
    const filePath = path.join(this._backupDir(deviceId), `${safeBackupId}.json`);
    if (!fs.existsSync(filePath)) return false;
    fs.unlinkSync(filePath);
    return true;
  }

  deleteDevice(deviceId) {
    const id = String(deviceId || '').trim().toLowerCase().replace(/[^a-z0-9_-]/g, '');
    if (!id || !this.state.devices[id]) {
      return { deleted: false, reason: 'device_not_found' };
    }
    if (Object.keys(this.state.devices).length <= 1) {
      return { deleted: false, reason: 'cannot_delete_last_device' };
    }
    delete this.state.devices[id];
    this._save();
    return { deleted: true, id };
  }

  reportInitialConfigFromDevice(target, configObj, deviceId = 'mama', force = false) {
    const dev = this.ensureDevice(deviceId);
    const slot = this.getConfig(target, deviceId);
    const pullFlag = target === 'app' ? 'app' : 'miDia';
    const hasPendingPull = Boolean(dev.pendingPull && dev.pendingPull[pullFlag]);
    if (!slot.config || force || hasPendingPull) {
      if (dev.pendingPull) dev.pendingPull[pullFlag] = false;
      return this.saveConfig(target, configObj, true, deviceId);
    }
    return slot;
  }

  requestPullFromDevice(deviceId, target) {
    const dev = this.ensureDevice(deviceId);
    if (!dev.pendingPull) dev.pendingPull = { app: false, miDia: false };
    const key = target === 'app' ? 'app' : 'miDia';
    dev.pendingPull[key] = true;
    this._save();
    return dev.pendingPull;
  }

  recordHeartbeat(deviceId, payload = {}) {
    const dev = this.ensureDevice(deviceId);
    const nowIso = new Date().toISOString();
    dev.telemetry.lastHeartbeatAt = nowIso;
    if (payload.appVersion) {
      dev.telemetry.appVersion = String(payload.appVersion);
      dev.telemetry.lastSeenApp = nowIso;
    }
    if (typeof payload.appVersionCode === 'number') {
      dev.telemetry.appVersionCode = payload.appVersionCode;
    }
    if (payload.miDiaVersion) {
      dev.telemetry.miDiaVersion = String(payload.miDiaVersion);
      dev.telemetry.lastSeenMiDia = nowIso;
    }
    if (typeof payload.miDiaVersionCode === 'number') {
      dev.telemetry.miDiaVersionCode = payload.miDiaVersionCode;
    }
    if (typeof payload.isDeviceOwner === 'boolean') {
      dev.telemetry.isDeviceOwner = payload.isDeviceOwner;
    }
    if (typeof payload.batteryPercent === 'number' && Number.isFinite(payload.batteryPercent)) {
      dev.telemetry.batteryPercent = Math.max(0, Math.min(100, Math.round(payload.batteryPercent)));
    }
    if (typeof payload.isCharging === 'boolean') {
      dev.telemetry.isCharging = payload.isCharging;
    }
    if (typeof payload.networkType === 'string' && payload.networkType.trim()) {
      dev.telemetry.networkType = payload.networkType.trim().slice(0, 40);
    }
    if (typeof payload.deviceModel === 'string' && payload.deviceModel.trim()) {
      dev.telemetry.deviceModel = payload.deviceModel.trim().slice(0, 60);
    }
    if (typeof payload.androidVersion === 'string' && payload.androidVersion.trim()) {
      dev.telemetry.androidVersion = payload.androidVersion.trim().slice(0, 30);
    }
    if (payload.permissions && typeof payload.permissions === 'object') {
      dev.telemetry.permissions = payload.permissions;
    }
    this._save();
    return {
      ok: true,
      deviceId: dev.id,
      serverTime: nowIso,
      updateChannel: dev.updateChannel,
      targetReleaseTag: dev.targetReleaseTag,
      policy: dev.policy,
      pendingPull: dev.pendingPull || { app: false, miDia: false }
    };
  }

  updateDevicePolicy(deviceId, updates = {}) {
    const dev = this.ensureDevice(deviceId);
    if (typeof updates.label === 'string' && updates.label.trim()) {
      dev.label = updates.label.trim();
    }
    if (typeof updates.updateChannel === 'string' && updates.updateChannel.trim()) {
      dev.updateChannel = updates.updateChannel.trim();
    }
    if (typeof updates.targetReleaseTag === 'string') {
      dev.targetReleaseTag = updates.targetReleaseTag.trim();
    }
    if (typeof updates.hideOfficialWhatsApp === 'boolean') {
      dev.policy.hideOfficialWhatsApp = updates.hideOfficialWhatsApp;
    }
    if (typeof updates.silentOtaEnabled === 'boolean') {
      dev.policy.silentOtaEnabled = updates.silentOtaEnabled;
    }
    if (typeof updates.osUpdateWindowStartHour === 'number') {
      dev.policy.osUpdateWindowStartHour = Math.max(0, Math.min(23, updates.osUpdateWindowStartHour));
    }
    if (typeof updates.osUpdateWindowEndHour === 'number') {
      dev.policy.osUpdateWindowEndHour = Math.max(0, Math.min(23, updates.osUpdateWindowEndHour));
    }
    this._save();
    return dev;
  }

  cloneDeviceConfig(sourceId, targetId) {
    const src = this.ensureDevice(sourceId);
    const dst = this.ensureDevice(targetId);
    if (src.appConfig.config) {
      this.saveConfig('app', JSON.parse(JSON.stringify(src.appConfig.config)), true, dst.id);
    }
    if (src.miDiaConfig.config) {
      this.saveConfig('mi-dia', JSON.parse(JSON.stringify(src.miDiaConfig.config)), true, dst.id);
    }
    return this.getDevice(dst.id);
  }

  getWhatsAppSettings() {
    return {
      allowGroups: Boolean(this.state.whatsapp.allowGroups),
      allowedChatIds: Array.isArray(this.state.whatsapp.allowedChatIds)
        ? this.state.whatsapp.allowedChatIds
        : []
    };
  }

  updateWhatsAppSettings({ allowGroups, allowedChatIds }) {
    if (typeof allowGroups === 'boolean') {
      this.state.whatsapp.allowGroups = allowGroups;
    }
    if (Array.isArray(allowedChatIds)) {
      this.state.whatsapp.allowedChatIds = allowedChatIds
        .map((id) => String(id).trim())
        .filter(Boolean);
    }
    this._save();
    return this.getWhatsAppSettings();
  }

  isChatAllowed(chatId, isGroup) {
    const settings = this.getWhatsAppSettings();
    if (isGroup && !settings.allowGroups) {
      return settings.allowedChatIds.includes(chatId);
    }
    if (settings.allowedChatIds.length > 0) {
      return settings.allowedChatIds.includes(chatId);
    }
    return true;
  }

  recordWhatsAppMessage({
    chatId,
    chatName,
    isGroup = false,
    messageId,
    fromMe = false,
    senderName = '',
    type = 'text',
    text = '',
    mediaId = null,
    mimeType = null,
    timestamp = Date.now()
  }) {
    if (!chatId || !this.isChatAllowed(chatId, isGroup)) {
      return null;
    }

    const existingChat = this.state.whatsapp.chats[chatId] || {
      id: chatId,
      name: chatName || senderName || chatId,
      isGroup,
      unreadCount: 0,
      lastMessagePreview: '',
      lastTimestamp: 0
    };

    const preview = text
      ? text.slice(0, 120)
      : type === 'image'
        ? '📷 Foto'
        : type === 'video'
          ? '🎬 Vídeo'
          : type === 'audio'
            ? '🎤 Nota de voz'
            : 'Mensaje';

    existingChat.name = chatName || existingChat.name;
    existingChat.isGroup = isGroup;
    existingChat.lastMessagePreview = preview;
    existingChat.lastTimestamp = Math.max(existingChat.lastTimestamp || 0, timestamp);
    if (!fromMe) {
      existingChat.unreadCount = (existingChat.unreadCount || 0) + 1;
    }
    this.state.whatsapp.chats[chatId] = existingChat;

    const list = this.state.whatsapp.messages[chatId] || [];
    if (!list.some((m) => m.id === messageId)) {
      list.push({
        id: messageId || `msg_${timestamp}_${Math.random().toString(36).slice(2, 8)}`,
        fromMe,
        senderName: senderName || existingChat.name,
        type,
        text,
        mediaId,
        mimeType,
        timestamp
      });
      this.state.whatsapp.messages[chatId] = list.slice(-100);
    }
    this._save();
    return existingChat;
  }

  listAllowedChats() {
    return Object.values(this.state.whatsapp.chats)
      .filter((c) => this.isChatAllowed(c.id, c.isGroup))
      .sort((a, b) => (b.lastTimestamp || 0) - (a.lastTimestamp || 0));
  }

  getChatMessages(chatId) {
    if (this.state.whatsapp.chats[chatId]) {
      this.state.whatsapp.chats[chatId].unreadCount = 0;
      this._save();
    }
    return this.state.whatsapp.messages[chatId] || [];
  }

  saveMediaBuffer(mediaId, buffer, mimeType = 'application/octet-stream') {
    const safeId = mediaId.replace(/[^a-zA-Z0-9._-]/g, '_');
    const filePath = path.join(this.mediaDir, safeId);
    const metaPath = path.join(this.mediaDir, `${safeId}.meta.json`);
    fs.writeFileSync(filePath, buffer);
    fs.writeFileSync(metaPath, JSON.stringify({ mimeType }), 'utf8');
    return safeId;
  }

  readMedia(mediaId) {
    const safeId = mediaId.replace(/[^a-zA-Z0-9._-]/g, '_');
    const filePath = path.join(this.mediaDir, safeId);
    const metaPath = path.join(this.mediaDir, `${safeId}.meta.json`);
    if (!fs.existsSync(filePath)) return null;
    let mimeType = 'application/octet-stream';
    if (fs.existsSync(metaPath)) {
      try {
        mimeType = JSON.parse(fs.readFileSync(metaPath, 'utf8')).mimeType || mimeType;
      } catch (_) {}
    }
    return { filePath, mimeType };
  }
}

module.exports = { PortalStore };
