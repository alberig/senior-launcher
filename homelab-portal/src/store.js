const fs = require('fs');
const path = require('path');

class PortalStore {
  constructor(dataDir) {
    this.dataDir = dataDir;
    this.mediaDir = path.join(dataDir, 'media');
    fs.mkdirSync(this.mediaDir, { recursive: true });
    this.stateFile = path.join(dataDir, 'portal_state.json');
    this.state = this._load();
  }

  _defaultState() {
    return {
      appConfig: { revision: 0, updatedAt: null, config: null },
      miDiaConfig: { revision: 0, updatedAt: null, config: null },
      whatsapp: {
        allowGroups: false,
        allowedChatIds: [], // Vacío = permitir todos los chats individuales; si tiene IDs, solo esos
        chats: {}, // chatId -> { id, name, isGroup, unreadCount, lastMessagePreview, lastTimestamp }
        messages: {} // chatId -> Array<{ id, fromMe, senderName, type, text, mediaId, mimeType, timestamp }>
      }
    };
  }

  _load() {
    try {
      if (fs.existsSync(this.stateFile)) {
        const parsed = JSON.parse(fs.readFileSync(this.stateFile, 'utf8'));
        return Object.assign(this._defaultState(), parsed);
      }
    } catch (_) {
      // Fallback al estado por defecto si el archivo está corrupto
    }
    return this._defaultState();
  }

  _save() {
    fs.writeFileSync(this.stateFile, JSON.stringify(this.state, null, 2), 'utf8');
  }

  getConfig(target) {
    return target === 'app' ? this.state.appConfig : this.state.miDiaConfig;
  }

  saveConfig(target, configObj, incrementRevision = true) {
    const slot = target === 'app' ? this.state.appConfig : this.state.miDiaConfig;
    const nextRevision = incrementRevision ? (slot.revision || 0) + 1 : Math.max(slot.revision || 0, 1);
    const updated = {
      revision: nextRevision,
      updatedAt: new Date().toISOString(),
      config: configObj
    };
    if (target === 'app') {
      this.state.appConfig = updated;
    } else {
      this.state.miDiaConfig = updated;
    }
    this._save();
    return updated;
  }

  reportInitialConfigFromDevice(target, configObj) {
    const slot = this.getConfig(target);
    if (!slot.config) {
      return this.saveConfig(target, configObj, false);
    }
    return slot;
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
      // Mantener los últimos 100 mensajes por chat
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
      } catch (_) {
        // Ignorar
      }
    }
    return { filePath, mimeType };
  }
}

module.exports = { PortalStore };
