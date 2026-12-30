const { contextBridge, ipcRenderer } = require('electron')

contextBridge.exposeInMainWorld('notificationApi', Object.freeze({
  health: () => ipcRenderer.invoke('api:health'),
  stats: () => ipcRenderer.invoke('api:stats'),
  notifications: (filters) => ipcRenderer.invoke('api:notifications', filters),
  notification: (id) => ipcRenderer.invoke('api:notification', id),
  send: (payload) => ipcRenderer.invoke('api:send', payload),
  channels: () => ipcRenderer.invoke('api:channels'),
  updateChannel: (payload) => ipcRenderer.invoke('api:update-channel', payload),
}))
