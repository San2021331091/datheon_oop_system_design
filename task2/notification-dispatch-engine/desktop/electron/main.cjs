const { app, BrowserWindow, ipcMain, shell } = require('electron')
const path = require('node:path')
require('dotenv').config({ path: path.resolve(__dirname, '../../.env') })
const axios = require('axios')

const api = axios.create({
  baseURL: process.env.NOTIFICATION_API_URL || 'http://127.0.0.1:8080',
  timeout: 7000,
  headers: { Accept: 'application/json' },
})

async function resultOf(request) {
  try {
    const response = await request
    return { ok: true, data: response.data }
  } catch (error) {
    const responseMessage = error?.response?.data?.message
    const message = responseMessage || error?.message || 'The backend could not complete this request.'
    return { ok: false, message, status: error?.response?.status }
  }
}

ipcMain.handle('api:health', () => resultOf(api.get('/api/health')))
ipcMain.handle('api:stats', () => resultOf(api.get('/api/notifications/stats')))
ipcMain.handle('api:notifications', (_event, filters) => resultOf(api.get('/api/notifications', { params: filters })))
ipcMain.handle('api:notification', (_event, id) => resultOf(api.get(`/api/notifications/${encodeURIComponent(id)}`)))
ipcMain.handle('api:send', (_event, payload) => resultOf(api.post('/api/notifications/send', payload)))
ipcMain.handle('api:channels', () => resultOf(api.get('/api/notifications/channels')))
ipcMain.handle('api:update-channel', (_event, payload) => resultOf(
  api.put(`/api/notifications/channels/${encodeURIComponent(payload.id.toUpperCase())}/config`, {
    enabled: payload.enabled,
    simulateFailure: payload.simulateFailure,
  }),
))

function createWindow() {
  const window = new BrowserWindow({
    width: 1440,
    height: 940,
    minWidth: 720,
    minHeight: 560,
    backgroundColor: '#f4f6fa',
    title: 'Signal Dispatch',
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  })
  window.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://')) shell.openExternal(url)
    return { action: 'deny' }
  })

  const devUrl = process.env.VITE_DEV_SERVER_URL
  if (devUrl) window.loadURL(devUrl)
  else window.loadFile(path.join(__dirname, '../dist/index.html'))
}

app.whenReady().then(() => {
  createWindow()
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow()
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit()
})
