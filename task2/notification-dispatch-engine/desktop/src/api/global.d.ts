import type { NotificationApi } from './types'

declare global {
  interface Window {
    notificationApi: NotificationApi
  }
}

export {}
