export type ChannelId = 'EMAIL' | 'SMS' | 'SLACK' | 'WHATSAPP'
export type NotificationStatus = 'SUCCESS' | 'FAILED'

export interface NotificationRequest {
  channel: ChannelId
  recipient: string
  subject?: string
  message: string
}

export interface NotificationRecord {
  id: number
  channel: ChannelId
  recipient: string
  subject?: string
  message: string
  status: NotificationStatus
  demo: boolean
  detail: string
  createdAt: string
}

export interface ChannelView {
  id: string
  name: string
  description: string
  enabled: boolean
  simulateFailure: boolean
  demo: boolean
}

export interface DailyActivity {
  day: string
  total: number
  successful: number
  failed: number
}

export interface ChannelStat {
  channel: string
  count: number
  percentage: number
}

export interface DashboardStats {
  total: number
  successful: number
  failed: number
  activeChannels: number
  successRate: number
  channelDistribution: ChannelStat[]
  dailyActivity: DailyActivity[]
}

export interface ApiResult<T> {
  ok: boolean
  data?: T
  message?: string
  status?: number
}

export interface NotificationApi {
  health: () => Promise<ApiResult<{ status: string; timestamp: string }>>
  stats: () => Promise<ApiResult<DashboardStats>>
  notifications: (filters?: { q?: string; channel?: string; status?: string }) => Promise<ApiResult<NotificationRecord[]>>
  notification: (id: number) => Promise<ApiResult<NotificationRecord>>
  send: (payload: NotificationRequest) => Promise<ApiResult<NotificationRecord>>
  channels: () => Promise<ApiResult<ChannelView[]>>
  updateChannel: (payload: Pick<ChannelView, 'id' | 'enabled' | 'simulateFailure'>) => Promise<ApiResult<ChannelView>>
}
