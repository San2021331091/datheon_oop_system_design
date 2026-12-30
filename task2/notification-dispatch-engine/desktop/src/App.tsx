import { useEffect, useMemo, useState, type FormEvent } from 'react'
import {
  Activity, ArrowRight, Bell, Check, CheckCircle2, Hash,
  ChevronDown, CircleHelp, Clock3, Code2, Cpu, GitBranch, HeartPulse, Layers3,
  LayoutDashboard, Mail, MessageCircle, MoreHorizontal, Radio, Search, Send,
  Settings, ShieldCheck, Smartphone, Sparkles, TerminalSquare, Wifi, X, XCircle,
  Zap, type LucideIcon,
} from 'lucide-react'
import type { ComponentProps } from 'react'
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion'
import { animated, useSpring } from '@react-spring/web'
import {
  Area, AreaChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer,
  Tooltip, XAxis, YAxis,
} from 'recharts'
import type { ChannelId, ChannelView, DashboardStats, NotificationRecord, NotificationRequest } from './api/types'

type Page = 'dashboard' | 'send' | 'channels' | 'history' | 'architecture' | 'settings'
type Toast = { kind: 'success' | 'error'; text: string }

const channelMeta: Record<ChannelId, { label: string; icon: LucideIcon; tone: string }> = {
  EMAIL: { label: 'Email', icon: Mail, tone: 'blue' },
  SMS: { label: 'SMS', icon: Smartphone, tone: 'green' },
  SLACK: { label: 'Slack', icon: Hash, tone: 'orange' },
  WHATSAPP: { label: 'WhatsApp', icon: MessageCircle, tone: 'violet' },
}

const nav: { id: Page; label: string; icon: LucideIcon; group?: string }[] = [
  { id: 'dashboard', label: 'Overview', icon: LayoutDashboard, group: 'WORKSPACE' },
  { id: 'send', label: 'Send notification', icon: Send },
  { id: 'channels', label: 'Channels', icon: Radio },
  { id: 'history', label: 'Delivery history', icon: Clock3, group: 'INSIGHTS' },
  { id: 'architecture', label: 'Architecture', icon: Layers3 },
  { id: 'settings', label: 'Settings', icon: Settings, group: 'SYSTEM' },
]

const emptyStats: DashboardStats = {
  total: 0, successful: 0, failed: 0, activeChannels: 0, successRate: 0,
  channelDistribution: [], dailyActivity: [],
}

async function unwrap<T>(result: Promise<{ ok: boolean; data?: T; message?: string }>): Promise<T> {
  const response = await result
  if (!response.ok || response.data === undefined) throw new Error(response.message || 'The backend is unavailable.')
  return response.data
}

function App() {
  const reduceMotion = useReducedMotion()
  const [page, setPage] = useState<Page>('dashboard')
  const [stats, setStats] = useState<DashboardStats>(emptyStats)
  const [records, setRecords] = useState<NotificationRecord[]>([])
  const [channels, setChannels] = useState<ChannelView[]>([])
  const [connected, setConnected] = useState<boolean | null>(null)
  const [toast, setToast] = useState<Toast | null>(null)
  const [loading, setLoading] = useState(true)

  const refresh = async () => {
    try {
      const [nextStats, nextRecords, nextChannels] = await Promise.all([
        unwrap(window.notificationApi.stats()),
        unwrap(window.notificationApi.notifications()),
        unwrap(window.notificationApi.channels()),
      ])
      setStats(nextStats)
      setRecords(nextRecords)
      setChannels(nextChannels)
      setConnected(true)
    } catch {
      setConnected(false)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void refresh()
    const timer = window.setInterval(() => {
      void window.notificationApi.health().then((result) => setConnected(result.ok && result.data?.status === 'UP'))
    }, 15000)
    return () => window.clearInterval(timer)
  }, [])

  useEffect(() => {
    if (!toast) return
    const timer = window.setTimeout(() => setToast(null), 4200)
    return () => window.clearTimeout(timer)
  }, [toast])

  const title = nav.find((item) => item.id === page)?.label ?? 'Overview'
  const onSent = (record: NotificationRecord) => {
    setRecords((current) => [record, ...current])
    setToast({ kind: record.status === 'SUCCESS' ? 'success' : 'error', text: record.detail })
    void refresh()
  }

  const updateChannel = async (next: ChannelView) => {
    try {
      const saved = await unwrap(window.notificationApi.updateChannel({
        id: next.id, enabled: next.enabled, simulateFailure: next.simulateFailure,
      }))
      setChannels((current) => current.map((channel) => channel.id === saved.id ? saved : channel))
      setToast({ kind: 'success', text: `${saved.name} demo controls updated.` })
      void refresh()
    } catch (error) {
      setToast({ kind: 'error', text: error instanceof Error ? error.message : 'Could not update the channel.' })
    }
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand-lockup">
          <div className="brand-mark"><Radio size={20} strokeWidth={2.2} /></div>
          <div className="brand-name">signal<span>dispatch</span><small>NOTIFICATION ENGINE</small></div>
          <button className="icon-button sidebar-collapse" aria-label="Collapse navigation"><MoreHorizontal size={18} /></button>
        </div>
        <div className="workspace-switcher">
          <div className="workspace-avatar">S</div>
          <div className="workspace-copy"><strong>Signal workspace</strong><small>Personal project</small></div>
          <ChevronDown size={15} />
        </div>
        <nav className="primary-nav" aria-label="Main navigation">
          {nav.map((item) => <div key={item.id}>
            {item.group && <div className="nav-group">{item.group}</div>}
              <button className={`nav-item ${page === item.id ? 'active' : ''}`} onClick={() => setPage(item.id)} aria-label={item.label} title={item.label}>
              <item.icon size={17} strokeWidth={1.9} /><span>{item.label}</span>
              {item.id === 'channels' && channels.length > 0 && <span className="nav-count">{channels.length}</span>}
              {item.id === 'architecture' && <span className="nav-new">NEW</span>}
            </button>
          </div>)}
        </nav>
        <div className="sidebar-bottom">
          <div className={`connection-card ${connected ? 'online' : connected === false ? 'offline' : ''}`}>
            <div className="connection-head"><span className="status-dot" />Backend {connected ? 'connected' : connected === false ? 'offline' : 'checking'}</div>
            <p>{connected ? 'Demo environment is ready' : connected === false ? 'Start the Spring Boot API' : 'Checking local API…'}</p>
            <div className="connection-footer"><span>API STATUS</span><span>v1.0.0</span></div>
          </div>
          <button className="profile-row" onClick={() => setPage('settings')}>
            <div className="profile-avatar">JD</div><div className="profile-copy"><strong>Jordan Davis</strong><small>Portfolio workspace</small></div><MoreHorizontal size={18} />
          </button>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumbs"><span>Workspace</span><span className="crumb-slash">/</span><strong>{title}</strong></div>
          <div className="topbar-actions">
            <span className="demo-pill"><span />DEMO MODE</span>
            <button className="top-icon" aria-label="Help"><CircleHelp size={17} /></button>
            <div className="top-avatar">JD</div>
          </div>
        </header>
        <div className="page-content">
          {!connected && connected !== null && <div className="backend-alert"><Wifi size={16} /><div><strong>Backend is not responding.</strong> Start the Spring Boot app on port 8080 to load live demo data.</div></div>}
          <AnimatePresence mode="wait" initial={false}>
            <motion.div
              key={page}
              className="page-transition"
              initial={reduceMotion ? false : { opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              exit={reduceMotion ? undefined : { opacity: 0, y: -4 }}
              transition={{ duration: reduceMotion ? 0 : 0.18, ease: 'easeOut' }}
            >
              {page === 'dashboard' && <Dashboard stats={stats} records={records} channels={channels} loading={loading} reduceMotion={reduceMotion} goTo={setPage} />}
              {page === 'send' && <SendPage channels={channels} onSent={onSent} onError={(message) => setToast({ kind: 'error', text: message })} />}
              {page === 'channels' && <ChannelsPage channels={channels} update={updateChannel} />}
              {page === 'history' && <HistoryPage records={records} />}
              {page === 'architecture' && <ArchitecturePage />}
              {page === 'settings' && <SettingsPage connected={connected} channels={channels.length} />}
            </motion.div>
          </AnimatePresence>
        </div>
      </main>
      <AnimatePresence>
        {toast && <motion.div className={`toast ${toast.kind}`} role="status" initial={reduceMotion ? false : { opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} exit={reduceMotion ? undefined : { opacity: 0, y: 6 }} transition={{ duration: reduceMotion ? 0 : 0.18 }}><span className="toast-icon">{toast.kind === 'success' ? <Check size={16} /> : <X size={16} />}</span><span>{toast.text}</span><button onClick={() => setToast(null)} aria-label="Dismiss"><X size={15} /></button></motion.div>}
      </AnimatePresence>
    </div>
  )
}

function PageHeading({ eyebrow, title, subtitle, action }: { eyebrow: string; title: string; subtitle: string; action?: ComponentProps<'div'>['children'] }) {
  return <div className="page-heading"><div><div className="eyebrow">{eyebrow}</div><h1>{title}</h1><p>{subtitle}</p></div>{action}</div>
}

function Dashboard({ stats, records, channels, loading, reduceMotion, goTo }: {
  stats: DashboardStats; records: NotificationRecord[]; channels: ChannelView[]; loading: boolean; reduceMotion: boolean | null; goTo: (page: Page) => void
}) {
  const recent = records.slice(0, 5)
  const chartChannels = stats.channelDistribution.filter((item) => item.count > 0)
  const cards = [
    { label: 'Total notifications', value: stats.total, detail: 'Across all channels', icon: Send, color: 'blue', note: 'Sample history' },
    { label: 'Successful', value: stats.successful, detail: `${stats.successRate}% delivery rate`, icon: CheckCircle2, color: 'green', note: 'Recorded' },
    { label: 'Failed', value: stats.failed, detail: 'Demo failures captured', icon: XCircle, color: 'red', note: 'In history' },
    { label: 'Active channels', value: stats.activeChannels, detail: 'Ready to dispatch', icon: Radio, color: 'violet', note: `${channels.length} registered` },
  ]

  return <>
    <PageHeading eyebrow={new Date().toLocaleDateString('en-US', { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' }).toUpperCase()} title="Good morning, Jordan" subtitle="Here’s what’s happening across your notification channels."
      action={<button className="button button-primary" onClick={() => goTo('send')}><Send size={15} /> New notification</button>} />
    <div className="metric-grid">
      {cards.map((card, index) => <motion.div className={`metric-card metric-${card.color}`} key={card.label} initial={reduceMotion ? false : { opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: reduceMotion ? 0 : 0.22, delay: reduceMotion ? 0 : index * 0.045 }}>
        <div className="metric-top"><span className="metric-icon"><card.icon size={17} /></span><button className="metric-menu" aria-label={`More ${card.label} options`}><MoreHorizontal size={17} /></button></div>
        <div className="metric-value">{loading ? <span className="skeleton-value" /> : <AnimatedNumber value={card.value} />}</div>
        <div className="metric-label">{card.label}</div>
        <div className="metric-bottom"><span>{card.detail}</span><span className="metric-note">{card.note}</span></div>
      </motion.div>)}
    </div>

    <div className="dashboard-grid">
      <section className="panel activity-panel">
        <div className="panel-heading"><div><h2>Notification activity</h2><p>Dispatch volume over the last 7 days</p></div><button className="select-button">Last 7 days <ChevronDown size={14} /></button></div>
        <div className="chart-summary"><strong>{stats.total.toLocaleString()}</strong><span>total dispatches</span><span className="chart-change"><Sparkles size={12} /> SAMPLE DATA <small>last 7 days</small></span></div>
        <div className="activity-chart">
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={stats.dailyActivity} margin={{ top: 10, right: 6, left: -20, bottom: 0 }}>
              <defs><linearGradient id="activityFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#4667ed" stopOpacity={0.22} /><stop offset="100%" stopColor="#4667ed" stopOpacity={0.015} /></linearGradient></defs>
              <CartesianGrid stroke="#edf0f5" vertical={false} strokeDasharray="3 3" />
              <XAxis dataKey="day" axisLine={false} tickLine={false} tick={{ fill: '#687386', fontSize: 11 }} dy={10} />
              <YAxis axisLine={false} tickLine={false} tick={{ fill: '#687386', fontSize: 11 }} />
              <Tooltip contentStyle={{ border: '1px solid #e8ebf1', borderRadius: 12, boxShadow: '0 8px 28px #19234414', fontSize: 12 }} />
              <Area type="monotone" dataKey="total" stroke="#536bf1" strokeWidth={2.6} fill="url(#activityFill)" activeDot={{ r: 5, fill: '#536bf1', stroke: '#fff', strokeWidth: 3 }} />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      </section>

      <section className="panel channel-panel">
        <div className="panel-heading"><div><h2>Channel distribution</h2><p>Share of all dispatches</p></div><button className="dots-button" aria-label="Channel chart options"><MoreHorizontal size={19} /></button></div>
        <div className="distribution-chart">
          <ResponsiveContainer width="100%" height="100%">
            <PieChart><Pie data={chartChannels} dataKey="count" nameKey="channel" innerRadius={67} outerRadius={91} paddingAngle={3} stroke="none" cornerRadius={4}>
              {chartChannels.map((entry) => <Cell key={entry.channel} fill={channelColor(entry.channel)} />)}
            </Pie><Tooltip formatter={(value: number, _name, item) => [`${value.toLocaleString()} notifications`, channelMeta[item.payload.channel as ChannelId]?.label ?? item.payload.channel]} /></PieChart>
          </ResponsiveContainer>
          <div className="donut-center"><strong>{stats.total.toLocaleString()}</strong><span>total</span></div>
        </div>
        <div className="channel-legend">
          {chartChannels.map((item) => <div className="legend-row" key={item.channel}><span className="legend-name"><i style={{ background: channelColor(item.channel) }} />{channelMeta[item.channel as ChannelId]?.label ?? item.channel}</span><strong>{item.percentage}%</strong></div>)}
        </div>
        <button className="text-link distribution-link" onClick={() => goTo('channels')}>Manage channels <ArrowRight size={14} /></button>
      </section>
    </div>

    <section className="panel recent-panel">
      <div className="panel-heading"><div><h2>Recent activity</h2><p>Your latest notification attempts</p></div><button className="text-link" onClick={() => goTo('history')}>View all <ArrowRight size={14} /></button></div>
      <div className="table-wrap"><table><thead><tr><th>CHANNEL</th><th>RECIPIENT</th><th>MESSAGE</th><th>STATUS</th><th>WHEN</th><th></th></tr></thead><tbody>
        {recent.map((record) => <HistoryRow key={record.id} record={record} compact />)}
        {recent.length === 0 && <tr><td colSpan={6} className="empty-row">{loading ? 'Loading demo history…' : 'No notifications yet. Send a demo notification to start.'}</td></tr>}
      </tbody></table></div>
    </section>
  </>
}

function AnimatedNumber({ value }: { value: number }) {
  const spring = useSpring({ number: value, config: { tension: 110, friction: 24 } })
  return <animated.span>{spring.number.to((number) => Math.round(number).toLocaleString())}</animated.span>
}

function SendPage({ channels, onSent, onError }: { channels: ChannelView[]; onSent: (record: NotificationRecord) => void; onError: (message: string) => void }) {
  const [channel, setChannel] = useState<ChannelId>('EMAIL')
  const [recipient, setRecipient] = useState('')
  const [subject, setSubject] = useState('')
  const [message, setMessage] = useState('')
  const [sending, setSending] = useState(false)
  const selected = channels.find((item) => item.id.toUpperCase() === channel)
  const channelLabel = channelMeta[channel].label

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setSending(true)
    try {
      const payload: NotificationRequest = { channel, recipient: recipient.trim(), subject: subject.trim(), message: message.trim() }
      const record = await unwrap(window.notificationApi.send(payload))
      onSent(record)
      setRecipient('')
      setSubject('')
      setMessage('')
    } catch (error) {
      onError(error instanceof Error ? error.message : 'Could not create notification.')
    } finally {
      setSending(false)
    }
  }

  return <>
    <PageHeading eyebrow="COMPOSE" title="Send a notification" subtitle="Create a safe demo dispatch and inspect how it moves through the engine." />
    <div className="compose-layout">
      <form className="panel compose-panel" onSubmit={submit}>
        <div className="compose-section-head"><span className="step-number">01</span><div><h2>Choose a channel</h2><p>Pick a registered sender strategy.</p></div></div>
        <div className="channel-picker">
          {channels.map((item) => {
            const id = item.id.toUpperCase() as ChannelId
            const meta = channelMeta[id]
            if (!meta) return null
            const Icon = meta.icon
            return <button type="button" key={item.id} disabled={!item.enabled} onClick={() => setChannel(id)} className={`channel-option ${channel === id ? 'selected' : ''} ${!item.enabled ? 'disabled' : ''}`}>
              <span className={`channel-option-icon tone-${meta.tone}`}><Icon size={17} /></span><span><strong>{meta.label}</strong><small>{item.enabled ? 'Demo sender ready' : 'Disabled'}</small></span>{channel === id && <CheckCircle2 size={17} className="selected-check" />}
            </button>
          })}
        </div>
        <div className="form-divider" />
        <div className="compose-section-head"><span className="step-number">02</span><div><h2>Message details</h2><p>Use example data; no external delivery takes place.</p></div></div>
        <label className="field-label" htmlFor="recipient">Recipient <span className="required">*</span></label>
        <input id="recipient" className="text-input" value={recipient} onChange={(event) => setRecipient(event.target.value)} required placeholder={channel === 'EMAIL' ? 'alex@example.com' : channel === 'SLACK' ? '#product-updates' : '+1 555 010 0123'} />
        {channel === 'EMAIL' && <><label className="field-label" htmlFor="subject">Subject <span className="required">*</span></label><input id="subject" className="text-input" value={subject} onChange={(event) => setSubject(event.target.value)} required placeholder="A quick update for you" /></>}
        <label className="field-label" htmlFor="message">Message <span className="required">*</span><span className="field-count">{message.length}/5000</span></label>
        <textarea id="message" className="text-input message-input" value={message} onChange={(event) => setMessage(event.target.value)} required maxLength={5000} placeholder="Write the message you want to preview…" rows={5} />
        <div className="send-footer"><span className="demo-note"><ShieldCheck size={15} /> Demo only · safe to explore</span><button type="submit" className="button button-primary" disabled={sending || !selected?.enabled}>{sending ? <><span className="button-spinner" /> Preparing…</> : <><Send size={15} /> Send demo notification</>}</button></div>
      </form>
      <aside className="compose-aside">
        <div className="preview-card"><div className="preview-label"><span className="eyebrow">MESSAGE PREVIEW</span><span className="preview-live"><span />LIVE</span></div><div className={`preview-channel tone-${channelMeta[channel].tone}`}><span className="preview-channel-icon">{(() => { const Icon = channelMeta[channel].icon; return <Icon size={16} /> })()}</span>{channelLabel} <ChevronDown size={14} /></div><div className="preview-address">TO <strong>{recipient || 'recipient'}</strong></div>{channel === 'EMAIL' && <div className="preview-subject">{subject || 'Your subject line'}</div>}<p className="preview-message">{message || 'Your message will appear here as you write it.'}</p><div className="preview-divider" /><div className="preview-stamp"><div><CheckCircle2 size={16} /><span>Dispatch preview</span></div><small>External delivery is disabled</small></div></div>
        <div className="tip-card"><span className="tip-icon"><Sparkles size={16} /></span><div><strong>Safe by design</strong><p>All four senders run in demo mode. Attempts are recorded in your local history without contacting a provider.</p></div></div>
      </aside>
    </div>
  </>
}

function ChannelsPage({ channels, update }: { channels: ChannelView[]; update: (channel: ChannelView) => Promise<void> }) {
  return <>
    <PageHeading eyebrow="CONFIGURATION" title="Channel management" subtitle="Manage demo availability and simulate provider failures. Controls are saved locally in H2." action={<span className="secure-note"><ShieldCheck size={15} /> No credentials required</span>} />
    <div className="channels-intro"><div className="channels-intro-icon"><Radio size={19} /></div><div><strong>4 sender strategies registered</strong><p>Each channel is discovered by the sender registry through Spring dependency injection.</p></div><span className="registered-badge"><span />REGISTERED</span></div>
    <div className="channel-management-grid">
      {channels.map((channel) => {
        const id = channel.id.toUpperCase() as ChannelId
        const meta = channelMeta[id]
        if (!meta) return null
        const Icon = meta.icon
        return <article className="panel channel-management-card" key={channel.id}>
          <div className="management-card-top"><span className={`channel-option-icon tone-${meta.tone}`}><Icon size={18} /></span><span className={`enabled-badge ${channel.enabled ? 'enabled' : 'paused'}`}><i />{channel.enabled ? 'Enabled' : 'Paused'}</span></div>
          <h2>{meta.label}</h2><p className="management-description">{channel.description}. Mock dispatches only.</p>
          <div className="management-divider" />
          <div className="control-row"><div><strong>Channel active</strong><small>Accept new demo attempts</small></div><button className={`switch ${channel.enabled ? 'on' : ''}`} role="switch" aria-checked={channel.enabled} aria-label={`${channel.enabled ? 'Disable' : 'Enable'} ${meta.label}`} onClick={() => void update({ ...channel, enabled: !channel.enabled })}><span /></button></div>
          <div className="control-row"><div><strong>Simulate failures</strong><small>Return a provider timeout</small></div><button className={`switch ${channel.simulateFailure ? 'on warning' : ''}`} role="switch" aria-checked={channel.simulateFailure} aria-label={`Toggle failure simulation for ${meta.label}`} onClick={() => void update({ ...channel, simulateFailure: !channel.simulateFailure })}><span /></button></div>
          {channel.simulateFailure && <div className="failure-callout"><Zap size={14} /> New attempts will be recorded as failed.</div>}
          <div className="provider-footer"><span><span className="provider-dot" />Demo provider</span><span>LOCAL</span></div>
        </article>
      })}
    </div>
    <div className="portfolio-callout"><div className="callout-icon"><GitBranch size={17} /></div><div><strong>Built for extension</strong><p>Add another <code>NotificationSender</code> component and the registry discovers it at startup. See the architecture walkthrough for the Push example.</p></div></div>
  </>
}

function HistoryPage({ records }: { records: NotificationRecord[] }) {
  const [query, setQuery] = useState('')
  const [channel, setChannel] = useState('ALL')
  const [status, setStatus] = useState('ALL')
  const [page, setPage] = useState(1)
  const pageSize = 10
  const filtered = useMemo(() => records.filter((record) => {
    const matchesQuery = !query || `${record.recipient} ${record.message} ${record.id} ${record.subject ?? ''}`.toLowerCase().includes(query.toLowerCase())
    return matchesQuery && (channel === 'ALL' || record.channel === channel) && (status === 'ALL' || record.status === status)
  }), [records, query, channel, status])
  const pages = Math.max(1, Math.ceil(filtered.length / pageSize))
  const visible = filtered.slice((page - 1) * pageSize, page * pageSize)
  useEffect(() => setPage(1), [query, channel, status])

  return <>
    <PageHeading eyebrow="DELIVERY LOG" title="Notification history" subtitle="Search and inspect every demo dispatch attempt." action={<span className="history-total"><Activity size={15} />{filtered.length.toLocaleString()} records</span>} />
    <section className="panel history-panel">
      <div className="history-toolbar"><label className="search-box"><Search size={16} /><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search recipient, message or ID…" /></label><div className="history-filters"><label><span>CHANNEL</span><select value={channel} onChange={(event) => setChannel(event.target.value)}><option value="ALL">All channels</option>{Object.entries(channelMeta).map(([id, meta]) => <option key={id} value={id}>{meta.label}</option>)}</select></label><label><span>STATUS</span><select value={status} onChange={(event) => setStatus(event.target.value)}><option value="ALL">All statuses</option><option value="SUCCESS">Successful</option><option value="FAILED">Failed</option></select></label></div></div>
      <div className="table-wrap history-table"><table><thead><tr><th>ID</th><th>CHANNEL</th><th>RECIPIENT</th><th>MESSAGE</th><th>STATUS</th><th>DATE & TIME</th><th>MODE</th></tr></thead><tbody>
        {visible.map((record) => <HistoryRow key={record.id} record={record} />)}
        {visible.length === 0 && <tr><td className="empty-row" colSpan={6}>No notifications match these filters.</td></tr>}
      </tbody></table></div>
      <div className="table-pagination"><span>Showing <strong>{filtered.length ? (page - 1) * pageSize + 1 : 0}–{Math.min(page * pageSize, filtered.length)}</strong> of <strong>{filtered.length.toLocaleString()}</strong></span><div><button disabled={page <= 1} onClick={() => setPage(page - 1)}>Previous</button><span>Page {page} of {pages}</span><button disabled={page >= pages} onClick={() => setPage(page + 1)}>Next</button></div></div>
    </section>
  </>
}

function HistoryRow({ record, compact = false }: { record: NotificationRecord; compact?: boolean }) {
  const meta = channelMeta[record.channel]
  const Icon = meta?.icon ?? Bell
  return <tr>{!compact && <td className="id-cell">#{record.id}</td>}<td><span className="table-channel"><span className={`table-channel-icon tone-${meta?.tone ?? 'blue'}`}><Icon size={14} /></span>{meta?.label ?? record.channel}</span></td><td className="recipient-cell">{record.recipient}</td><td className="message-cell"><span>{record.subject || record.message}</span>{!compact && record.subject && <small>{record.message}</small>}</td><td><span className={`status-badge ${record.status.toLowerCase()}`}><i />{record.status === 'SUCCESS' ? 'Successful' : 'Failed'}</span></td><td className="date-cell">{relativeTime(record.createdAt)}</td>{!compact && <td><span className="demo-mode-cell"><span />Demo</span></td>}{compact && <td><span className="row-demo"><span />Demo</span></td>}</tr>
}

function ArchitecturePage() {
  const principles = [
    { letter: 'S', title: 'Single responsibility', text: 'The service routes, validators validate, senders dispatch, and history owns persistence.', tone: 'blue' },
    { letter: 'O', title: 'Open / closed', text: 'Register a new sender through dependency injection; NotificationService stays unchanged.', tone: 'purple' },
    { letter: 'L', title: 'Liskov substitution', text: 'Every sender honors the same channel and result contract, including predictable failures.', tone: 'green' },
    { letter: 'I', title: 'Interface segregation', text: 'Focused sender, configuration, status, and repository ports keep dependencies small.', tone: 'orange' },
    { letter: 'D', title: 'Dependency inversion', text: 'The application service depends on sender and persistence abstractions, not providers.', tone: 'pink' },
  ]
  return <>
    <PageHeading eyebrow="ENGINEERING NOTES" title="Architecture & SOLID" subtitle="A channel-agnostic dispatch core, designed to grow without adding branches to the service." action={<span className="architecture-tag"><Code2 size={15} />SPRING BOOT · JAVA 21</span>} />
    <section className="architecture-flow panel">
      <div className="flow-heading"><div><span className="eyebrow">REQUEST LIFECYCLE</span><h2>One contract. Many channels.</h2></div><span className="flow-di-badge"><Cpu size={14} /> Spring DI</span></div>
      <div className="flow-canvas">
        <div className="flow-node request-node"><span className="flow-node-icon pale"><Bell size={18} /></span><strong>Notification<br />request</strong><small>REST API</small></div><ArrowRight className="flow-arrow" size={20} />
        <div className="flow-node service-node"><span className="flow-node-icon"><Zap size={18} /></span><strong>Notification<br />service</strong><small>Application layer</small></div><ArrowRight className="flow-arrow" size={20} />
        <div className="flow-node registry-node"><span className="flow-node-icon"><GitBranch size={18} /></span><strong>Sender<br />registry</strong><small>Channel lookup</small></div>
        <div className="flow-fan"><span /><span /><span /><span /></div>
        <div className="flow-senders">
          {(['EMAIL', 'SMS', 'SLACK', 'WHATSAPP'] as ChannelId[]).map((channel) => { const meta = channelMeta[channel]; const Icon = meta.icon; return <div className="flow-sender" key={channel}><span className={`flow-sender-icon tone-${meta.tone}`}><Icon size={14} /></span><strong>{meta.label}NotificationSender</strong><Check size={14} /></div> })}
        </div>
        <div className="flow-open"><span><Sparkles size={18} /></span><strong>Open for<br />extension</strong><small>Push, in-app,<br />and beyond</small></div>
      </div>
      <div className="flow-legend"><span><i className="legend-blue" />Application flow</span><span><i className="legend-green" />Interface implementations</span><span><i className="legend-dash" />Additive extension</span></div>
    </section>
    <div className="solid-section-title"><div><span className="eyebrow">DESIGN PRINCIPLES</span><h2>Five principles, visible in the code</h2></div><a href="https://en.wikipedia.org/wiki/SOLID" target="_blank" rel="noreferrer">SOLID overview <ArrowRight size={14} /></a></div>
    <div className="solid-grid">{principles.map((principle) => <article className={`solid-card solid-${principle.tone}`} key={principle.letter}><span className="solid-letter">{principle.letter}</span><div><h3>{principle.title}</h3><p>{principle.text}</p></div><CheckCircle2 size={17} className="solid-check" /></article>)}</div>
    <section className="extension-panel panel"><div className="extension-copy"><span className="eyebrow">OPEN / CLOSED IN PRACTICE</span><h2>Add Push without editing NotificationService</h2><p>Implement the same sender port and register it as a Spring component. The existing registry discovers it automatically.</p><div className="extension-steps"><span><i>1</i>Implement <code>NotificationSender</code></span><span><i>2</i>Return <code>NotificationChannel.PUSH</code></span><span><i>3</i>Register through Spring</span></div></div><div className="code-card"><div className="code-top"><span><i /><i /><i /></span><small>PushNotificationSender.java</small><TerminalSquare size={15} /></div><pre><code><span className="code-purple">@Component</span>{'\n'}<span className="code-purple">public class</span> <span className="code-blue">PushNotificationSender</span>{'\n'}  <span className="code-purple">implements</span> <span className="code-blue">NotificationSender</span> {'{'}{'\n'}  <span className="code-purple">public</span> NotificationChannel <span className="code-yellow">getChannel</span>() {'{'}{'\n'}    <span className="code-purple">return</span> NotificationChannel.<span className="code-green">PUSH</span>;{'\n'}  {'}'}{'\n'}  <span className="code-comment">// implement the same send contract</span>{'\n'}{'}'}</code></pre></div></section>
  </>
}

function SettingsPage({ connected, channels }: { connected: boolean | null; channels: number }) {
  return <>
    <PageHeading eyebrow="PREFERENCES" title="Workspace settings" subtitle="Application status and workspace details." />
    <div className="settings-grid"><section className="panel settings-card"><div className="settings-card-head"><span><HeartPulse size={18} /></span><div><h2>Backend connection</h2><p>Spring Boot API reachability</p></div></div><div className={`settings-state ${connected ? 'ok' : 'bad'}`}><i />{connected ? 'Connected and healthy' : connected === false ? 'Not connected' : 'Checking connection'}</div><div className="settings-detail"><span>Base URL</span><code>http://127.0.0.1:8080</code></div><div className="settings-detail"><span>Health endpoint</span><code>GET /api/health</code></div></section>
      <section className="panel settings-card"><div className="settings-card-head"><span><ShieldCheck size={18} /></span><div><h2>Demo safety</h2><p>No external provider requests</p></div></div><div className="settings-state ok"><i />All sender implementations are mocked</div><div className="settings-detail"><span>Registered channels</span><strong>{channels} demo senders</strong></div><div className="settings-detail"><span>History storage</span><strong>Local H2 database</strong></div></section>
      <section className="panel settings-card wide"><div className="settings-card-head"><span><TerminalSquare size={18} /></span><div><h2>Project information</h2><p>Workspace overview and demo configuration.</p></div></div><div className="developer-stack"><span><strong>PROJECT</strong>Signal Dispatch</span><span><strong>CHANNELS</strong>{channels} demo senders</span><span><strong>MODE</strong>Local demo workspace</span><span><strong>API DOCS</strong><code>/v3/api-docs</code></span></div></section></div>
  </>
}

function channelColor(channel: string) {
  return ({ EMAIL: '#4d6cf1', SMS: '#2fb885', SLACK: '#f39a52', WHATSAPP: '#a16ced' } as Record<string, string>)[channel] ?? '#9ba5b7'
}

function relativeTime(value: string) {
  const seconds = Math.max(0, Math.floor((Date.now() - new Date(value).getTime()) / 1000))
  if (seconds < 60) return 'Just now'
  if (seconds < 3600) return `${Math.floor(seconds / 60)} min ago`
  if (seconds < 86400) return `${Math.floor(seconds / 3600)} hr ago`
  return new Date(value).toLocaleDateString(undefined, { month: 'short', day: 'numeric' })
}

export default App
