import type { ApiResult, ChannelView, DashboardStats, NotificationRecord, NotificationRequest } from './types'

async function request<T>(path: string, init?: RequestInit): Promise<ApiResult<T>> {
  try {
    const headers = new Headers(init?.headers)
    headers.set('Accept', 'application/json')
    headers.set('Content-Type', 'application/json')
    const response = await fetch(path, {
      ...init,
      headers,
    })
    const body = await response.json()
    return response.ok
      ? { ok: true, data: body as T }
      : { ok: false, message: body.message || 'The backend could not complete this request.', status: response.status }
  } catch {
    return { ok: false, message: 'The backend is unavailable. Start Spring Boot on port 8080.' }
  }
}

export function installBrowserDevBridge() {
  if (!import.meta.env.DEV || window.notificationApi) return

  const query = (filters?: { q?: string; channel?: string; status?: string }) => {
    const params = new URLSearchParams()
    Object.entries(filters ?? {}).forEach(([key, value]) => value && params.set(key, value))
    const encoded = params.toString()
    const suffix = encoded ? `?${encoded}` : ''
    return request<NotificationRecord[]>(`/api/notifications${suffix}`)
  }

  window.notificationApi = {
    health: () => request<{ status: string; timestamp: string }>('/api/health'),
    stats: () => request<DashboardStats>('/api/notifications/stats'),
    notifications: query,
    notification: (id) => request(`/api/notifications/${id}`),
    send: (payload: NotificationRequest) => request<NotificationRecord>('/api/notifications/send', {
      method: 'POST', body: JSON.stringify(payload),
    }),
    channels: () => request<ChannelView[]>('/api/notifications/channels'),
    updateChannel: (payload) => request<ChannelView>(`/api/notifications/channels/${payload.id.toUpperCase()}/config`, {
      method: 'PUT', body: JSON.stringify({ enabled: payload.enabled, simulateFailure: payload.simulateFailure }),
    }),
  }
}
