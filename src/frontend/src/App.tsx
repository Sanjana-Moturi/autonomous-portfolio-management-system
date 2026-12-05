import { useState, type FormEvent } from 'react'
import {
  Activity,
  ArrowUpRight,
  BarChart3,
  BriefcaseBusiness,
  CheckCircle2,
  ChevronDown,
  CircleHelp,
  Command,
  FileCheck2,
  LayoutDashboard,
  LockKeyhole,
  LogOut,
  Menu,
  RefreshCw,
  ShieldCheck,
  SlidersHorizontal,
  Wallet,
  X,
} from 'lucide-react'
import { api, clearCredentials, getApiErrorMessage, setCredentials } from './api/client'
import type { Instrument } from './types/api'
import './App.css'
import ClientsModule from './components/ClientsModule'
import PortfoliosModule from './components/PortfoliosModule'
import SimulationsModule from './components/SimulationsModule'
import RiskComplianceModule from './components/RiskComplianceModule'

type LoginProps = {
  onLogin: (username: string, password: string) => Promise<void>
}

function Login({ onLogin }: LoginProps) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [showPassword, setShowPassword] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setLoading(true)

    try {
      await onLogin(username.trim(), password)
    } catch (loginError) {
      setError(getApiErrorMessage(loginError))
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="login-page">
      <section className="login-visual">
        <div className="visual-top">
          <div className="brand-lockup">
            <div className="brand-mark"><Command size={21} strokeWidth={2.4} /></div>
            <span>PORTFOLIO<span className="brand-light"> INTELLIGENCE</span></span>
          </div>
          <span className="visual-tag">INSTITUTIONAL PORTFOLIO OPERATIONS</span>
        </div>

        <div className="visual-content">
          <div className="eyebrow"><span className="eyebrow-dot" /> AUTONOMOUS PORTFOLIO MANAGEMENT</div>
          <h1>Clarity in every<br /><span>investment decision.</span></h1>
          <p className="visual-description">
            A unified workspace for portfolio operations, risk oversight,
            compliance decisions and investment simulations.
          </p>

          <div className="visual-graphic" aria-hidden="true">
            <div className="graphic-orbit orbit-one" />
            <div className="graphic-orbit orbit-two" />
            <div className="graphic-center"><BarChart3 size={36} /></div>
            <div className="graphic-node node-one"><Activity size={17} /></div>
            <div className="graphic-node node-two"><ShieldCheck size={17} /></div>
            <div className="graphic-node node-three"><Wallet size={17} /></div>
            <div className="graphic-line line-one" />
            <div className="graphic-line line-two" />
          </div>
        </div>

        <div className="visual-footer">
          <span>SECURE OPERATIONS ENVIRONMENT</span>
          <span>JAVA 21 <i /> SPRING BOOT <i /> REACT</span>
        </div>
      </section>

      <section className="login-panel">
        <div className="login-panel-top">
          <span className="mobile-brand"><Command size={19} /> PORTFOLIO INTELLIGENCE</span>
          <span className="secure-label"><LockKeyhole size={14} /> SECURE SIGN IN</span>
        </div>

        <div className="login-form-wrap">
          <div className="login-icon"><ShieldCheck size={25} /></div>
          <p className="form-overline">WELCOME BACK</p>
          <h2>Sign in to your workspace</h2>
          <p className="form-subtitle">
            Use your backend account credentials to access the operations console.
          </p>

          <form onSubmit={handleSubmit} className="login-form">
            <label htmlFor="username">Username</label>
            <input
              id="username"
              type="text"
              autoComplete="username"
              placeholder="Enter your username"
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              required
              disabled={loading}
            />

            <div className="password-label-row">
              <label htmlFor="password">Password</label>
            </div>
            <div className="password-input-wrap">
              <input
                id="password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                placeholder="Enter your password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
                disabled={loading}
              />
              <button
                className="password-toggle"
                type="button"
                onClick={() => setShowPassword((visible) => !visible)}
                disabled={loading}
              >
                {showPassword ? 'HIDE' : 'SHOW'}
              </button>
            </div>

            {error && (
              <div className="login-error" role="alert">
                <span className="error-indicator">!</span>
                <span>{error}</span>
              </div>
            )}

            <button className="login-submit" type="submit" disabled={loading}>
              {loading ? (
                <><span className="button-spinner" /> Verifying credentials...</>
              ) : (
                <>Sign in securely <ArrowUpRight size={17} /></>
              )}
            </button>
          </form>

          <div className="login-security-note">
            <LockKeyhole size={15} />
            <span>Credentials are held in memory for this session and are not saved in browser storage.</span>
          </div>
        </div>

        <div className="login-panel-footer">
          <span>PORTFOLIO INTELLIGENCE</span>
          <span>OPERATIONS CONSOLE · V1</span>
        </div>
      </section>
    </main>
  )
}

const navigation = [
  { label: 'Overview', icon: LayoutDashboard, section: 'overview' },
  { label: 'Instruments', icon: BarChart3, section: 'instruments' },
  { label: 'Clients', icon: BriefcaseBusiness, section: 'clients' },
  { label: 'Portfolios', icon: Wallet, section: 'portfolios' },
  { label: 'Simulations', icon: Activity, section: 'simulations' },
]

const oversightNavigation = [
  { label: 'Risk & compliance', icon: ShieldCheck, section: 'risk' },
  { label: 'Audit trail', icon: FileCheck2, section: 'audit' },
]

type Section = 'overview' | 'instruments' | 'clients' | 'portfolios' | 'simulations' | 'risk' | 'audit'

type WorkspaceProps = {
  username: string
  instruments: Instrument[]
  onLogout: () => void
  onRefresh: () => Promise<void>
}

function Workspace({ username, instruments, onLogout, onRefresh }: WorkspaceProps) {
  const [activeSection, setActiveSection] = useState<Section>('overview')
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const [refreshing, setRefreshing] = useState(false)
  const [refreshKey, setRefreshKey] = useState(0)
  const [refreshError, setRefreshError] = useState('')

  const activeInstruments = instruments.filter((instrument) => instrument.active).length

  async function refreshData() {
    setRefreshing(true)
    setRefreshError('')

    try {
      await onRefresh()
    } catch (error) {
      setRefreshError(getApiErrorMessage(error))
    } finally {
      setRefreshing(false)
    }
  }

  function navigate(section: Section) {
    setActiveSection(section)
    setRefreshKey((current) => current + 1)
    setSidebarOpen(false)

    if (section === 'overview' || section === 'instruments') {
      void refreshData()
    }
  }
  const sectionTitles: Record<Section, string> = {
    overview: 'Overview',
    instruments: 'Financial instruments',
    clients: 'Client management',
    portfolios: 'Portfolio management',
    simulations: 'Simulation centre',
    risk: 'Risk & compliance',
    audit: 'Audit trail',
  }

  return (
    <div className="app-shell">
      {sidebarOpen && <button className="sidebar-backdrop" aria-label="Close navigation" onClick={() => setSidebarOpen(false)} />}
      <aside className={`sidebar ${sidebarOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand-mark"><Command size={20} strokeWidth={2.4} /></div>
          <div className="sidebar-brand-text">
            <strong>PORTFOLIO</strong>
            <span>INTELLIGENCE</span>
          </div>
          <button className="mobile-close" onClick={() => setSidebarOpen(false)} aria-label="Close menu"><X size={19} /></button>
        </div>

        <div className="workspace-switcher">
          <div className="workspace-avatar">PI</div>
          <div className="workspace-name"><strong>Operations</strong><span>Management workspace</span></div>
          <ChevronDown size={15} />
        </div>

        <nav className="side-navigation" aria-label="Main navigation">
          <p className="nav-caption">WORKSPACE</p>
          {navigation.map((item) => {
            const Icon = item.icon
            return (
              <button
                key={item.section}
                className={`nav-item ${activeSection === item.section ? 'nav-item-active' : ''}`}
                onClick={() => navigate(item.section as Section)}
              >
                <Icon size={18} strokeWidth={1.8} />
                <span>{item.label}</span>
                {item.section === 'instruments' && <span className="nav-count">{instruments.length}</span>}
              </button>
            )
          })}

          <p className="nav-caption nav-caption-spaced">GOVERNANCE</p>
          {oversightNavigation.map((item) => {
            const Icon = item.icon
            return (
              <button
                key={item.section}
                className={`nav-item ${activeSection === item.section ? 'nav-item-active' : ''}`}
                onClick={() => navigate(item.section as Section)}
              >
                <Icon size={18} strokeWidth={1.8} />
                <span>{item.label}</span>
              </button>
            )
          })}
        </nav>

        <div className="sidebar-bottom">
          <div className="sidebar-help">
            <div className="help-icon"><CircleHelp size={17} /></div>
            <div><strong>Need assistance?</strong><span>Workspace support</span></div>
          </div>
          <div className="sidebar-user">
            <div className="user-avatar">{username.slice(0, 1).toUpperCase()}</div>
            <div className="user-details"><strong>{username}</strong><span>Authenticated session</span></div>
            <button className="logout-icon" onClick={onLogout} aria-label="Sign out" title="Sign out"><LogOut size={17} /></button>
          </div>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div className="topbar-left">
            <button className="mobile-menu" onClick={() => setSidebarOpen(true)} aria-label="Open navigation"><Menu size={21} /></button>
            <div className="breadcrumb"><span>Workspace</span><span className="breadcrumb-slash">/</span><strong>{sectionTitles[activeSection]}</strong></div>
          </div>
          <div className="topbar-right">
            <div className="connection-status"><span className="status-dot" /> Backend connected</div>
            <div className="topbar-divider" />
            <div className="topbar-user"><span className="topbar-avatar">{username.slice(0, 1).toUpperCase()}</span><span>{username}</span></div>
            <button className="topbar-logout" onClick={onLogout} title="Sign out" aria-label="Sign out"><LogOut size={17} /></button>
          </div>
        </header>

        <div className="page-content">
          {refreshError && (
            <div className="module-alert module-alert-error" role="alert">
              <span>{refreshError}</span>
            </div>
          )}
          {activeSection === 'overview' && (
            <>
              <div className="page-heading">
                <div>
                  <p className="page-eyebrow">OPERATIONS WORKSPACE</p>
                  <h1>Good to see you.</h1>
                  <p className="page-description">Your portfolio operations environment is connected to the backend.</p>
                </div>
                <button className="secondary-button" onClick={refreshData} disabled={refreshing}>
                  <RefreshCw size={15} className={refreshing ? 'spin' : ''} />
                  Refresh data
                </button>
              </div>

              <div className="connection-banner">
                <div className="banner-check"><CheckCircle2 size={19} /></div>
                <div className="banner-copy">
                  <strong>Backend connection verified</strong>
                  <span>Authenticated successfully. Instrument data below is retrieved from the live API.</span>
                </div>
                <span className="banner-environment">LIVE API</span>
              </div>

              <div className="section-heading">
                <div><h2>Environment snapshot</h2><p>Live values returned by the backend</p></div>
                <span className="updated-label"><span className="status-dot" /> Connected</span>
              </div>

              <div className="metric-grid">
                <article className="metric-card">
                  <div className="metric-top"><span>Total instruments</span><div className="metric-icon teal-icon"><BarChart3 size={18} /></div></div>
                  <div className="metric-value">{instruments.length}</div>
                  <div className="metric-foot">Records returned by instruments API</div>
                </article>
                <article className="metric-card">
                  <div className="metric-top"><span>Active instruments</span><div className="metric-icon green-icon"><ArrowUpRight size={18} /></div></div>
                  <div className="metric-value">{activeInstruments}</div>
                  <div className="metric-foot">Currently marked active by backend</div>
                </article>
                <article className="metric-card">
                  <div className="metric-top">
                    <span>Data connection</span>
                    <div className="metric-icon green-icon"><Activity size={18} /></div>
                  </div>
                  <div className="metric-value">LIVE</div>
                  <div className="metric-foot">Authenticated backend API</div>
                </article>
              </div>

              <InstrumentTable instruments={instruments} onViewAll={() => navigate('instruments')} />
              <div className="honesty-note">
                <SlidersHorizontal size={16} />
                <span>Portfolio valuations, client totals, risk indicators and simulation performance will appear here after their corresponding live API integrations are connected.</span>
              </div>
            </>
          )}

          {activeSection === 'instruments' && (
            <>
              <div className="page-heading">
                <div><p className="page-eyebrow">MARKET DATA</p><h1>Financial instruments</h1><p className="page-description">Instrument records retrieved from the backend.</p></div>
                <button className="secondary-button" onClick={refreshData} disabled={refreshing}><RefreshCw size={15} className={refreshing ? 'spin' : ''} /> Refresh data</button>
              </div>
              <InstrumentTable instruments={instruments} />
            </>
          )}
          {activeSection === 'clients' && <ClientsModule key={refreshKey} />}
          {activeSection === 'portfolios' && <PortfoliosModule key={refreshKey} />}
          {activeSection === 'simulations' && <SimulationsModule key={refreshKey} />}
          {activeSection === 'risk' && <RiskComplianceModule key={refreshKey} />}
          {!['overview', 'instruments', 'clients', 'portfolios', 'simulations', 'risk'].includes(activeSection) && (
            <div className="module-placeholder">
              <div className="module-placeholder-icon"><SlidersHorizontal size={24} /></div>
              <p className="page-eyebrow">WORKSPACE MODULE</p>
              <h1>{sectionTitles[activeSection]}</h1>
              <p>This module has not yet been connected to its complete backend workflow. It will be enabled after its API integration and data validation are implemented.</p>
              <button className="secondary-button" onClick={() => navigate('overview')}><LayoutDashboard size={15} /> Return to overview</button>
            </div>
          )}
        </div>

        <footer className="app-footer">
          <span>PORTFOLIO INTELLIGENCE <i /> OPERATIONS CONSOLE</span>
          <span>SESSION ACTIVE <i /> JAVA 21 · SPRING BOOT</span>
        </footer>
      </main>
    </div>
  )
}

function InstrumentTable({ instruments, onViewAll }: { instruments: Instrument[]; onViewAll?: () => void }) {
  return (
    <section className="data-panel">
      <div className="panel-heading">
        <div><h2>Instrument register</h2><p>Latest instrument records from the backend</p></div>
        {onViewAll && <button className="text-button" onClick={onViewAll}>View all instruments <ArrowUpRight size={15} /></button>}
      </div>

      {instruments.length === 0 ? (
        <div className="empty-state">
          <div className="empty-icon"><BarChart3 size={22} /></div>
          <strong>No instruments returned</strong>
          <span>The API connection succeeded, but the instrument register is currently empty.</span>
        </div>
      ) : (
        <div className="table-scroll">
          <table className="instrument-table">
            <thead><tr><th>INSTRUMENT</th><th>ISSUER</th><th>SECTOR</th><th>RATING</th><th>CURRENCY</th><th>MATURITY</th><th>STATUS</th></tr></thead>
            <tbody>
              {instruments.map((instrument) => (
                <tr key={instrument.id}>
                  <td><div className="instrument-name">{instrument.instrumentCode}</div><span className="instrument-sub">{instrument.issuerCode}</span></td>
                  <td>{instrument.issuerName}</td>
                  <td>{instrument.sector}</td>
                  <td><span className="rating-pill">{instrument.creditRating}</span></td>
                  <td>{instrument.currency}</td>
                  <td>{instrument.maturityDate}</td>
                  <td><span className={`status-pill ${instrument.active ? 'status-active' : 'status-inactive'}`}><i />{instrument.active ? 'Active' : 'Inactive'}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <div className="panel-footer"><span>{instruments.length} instrument record{instruments.length === 1 ? '' : 's'}</span><span>Source: /api/v1/instruments</span></div>
    </section>
  )
}

function App() {
  const [authenticated, setAuthenticated] = useState(false)
  const [username, setUsername] = useState('')
  const [instruments, setInstruments] = useState<Instrument[]>([])

  async function handleLogin(user: string, password: string) {
    setCredentials(user, password)
    try {
      await api.verifyCredentials()
      const instrumentData = await api.getInstruments()
      setUsername(user)
      setInstruments(instrumentData)
      setAuthenticated(true)
    } catch (error) {
      clearCredentials()
      throw error
    }
  }

  async function refreshInstruments() {
    const data = await api.getInstruments()
    setInstruments(data)
  }

  function handleLogout() {
    clearCredentials()
    setAuthenticated(false)
    setUsername('')
    setInstruments([])
  }

  if (!authenticated) {
    return <Login onLogin={handleLogin} />
  }

  return (
    <Workspace
      username={username}
      instruments={instruments}
      onLogout={handleLogout}
      onRefresh={refreshInstruments}
    />
  )
}

export default App
