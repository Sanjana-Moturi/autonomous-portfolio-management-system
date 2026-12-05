
import { useState, type FormEvent } from 'react'
import {
  AlertCircle,
  ArrowDownToLine,
  BriefcaseBusiness,
  CheckCircle2,
  Search,
  ShieldCheck,
  UserPlus,
} from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client'
import type {
  Client,
  ClientStatus,
  CreateClientRequest,
  InvestmentObjective,
  RiskTolerance,
  RestrictionType,
} from '../types/api'

const initialForm: CreateClientRequest = {
  clientCode: '',
  displayName: '',
  riskTolerance: 'MODERATE',
  investmentObjective: 'TOTAL_RETURN',
  investmentHorizonDays: 365,
  baseCurrency: 'INR',
  liquidityReserve: 0,
  maxDrawdownPct: 10,
  minimumCashPct: 5,
  maxSingleIssuerExposurePct: 20,
  maxSectorExposurePct: 40,
  maxDurationYears: 5,
  restrictions: [],
}

const objectives: { value: InvestmentObjective; label: string }[] = [
  { value: 'CAPITAL_PRESERVATION', label: 'Capital preservation' },
  { value: 'INCOME', label: 'Income' },
  { value: 'GROWTH', label: 'Growth' },
  { value: 'TOTAL_RETURN', label: 'Total return' },
]

const riskLevels: { value: RiskTolerance; label: string }[] = [
  { value: 'CONSERVATIVE', label: 'Conservative' },
  { value: 'MODERATE', label: 'Moderate' },
  { value: 'AGGRESSIVE', label: 'Aggressive' },
]

const restrictionTypes: { value: RestrictionType; label: string }[] = [
  { value: 'ISSUER', label: 'Issuer' },
  { value: 'SECTOR', label: 'Sector' },
  { value: 'INSTRUMENT', label: 'Instrument' },
]

function formatDate(value: string): string {
  return new Date(value).toLocaleString()
}

function formatValue(value: number | string | undefined): string {
  if (value === undefined || value === null) return '—'
  return Number(value).toLocaleString('en-IN', {
    maximumFractionDigits: 2,
  })
}


function ClientDetails({
  client,
  onClientUpdated,
}: {
  client: Client
  onClientUpdated: (updated: Client) => void
}) {
  const profile = client.investmentProfile
  const [displayName, setDisplayName] = useState(client.displayName)
  const [savingName, setSavingName] = useState(false)
  const [savingStatus, setSavingStatus] = useState(false)
  const [actionError, setActionError] = useState('')
  const [actionSuccess, setActionSuccess] = useState('')

  async function handleNameUpdate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setActionError('')
    setActionSuccess('')

    if (!displayName.trim() || displayName.trim().length > 120) {
      setActionError('Display name must contain 1–120 characters.')
      return
    }

    setSavingName(true)
    try {
      const updated = await api.updateClientDisplayName(
        client.id,
        displayName.trim(),
      )
      onClientUpdated(updated)
      setDisplayName(updated.displayName)
      setActionSuccess('Client display name updated successfully.')
    } catch (error) {
      setActionError(getApiErrorMessage(error))
    } finally {
      setSavingName(false)
    }
  }

  async function handleStatusUpdate(status: ClientStatus) {
    if (status === client.status) return

    const confirmed = window.confirm(
      `Are you sure you want to change ${client.clientCode} from ${client.status} to ${status}?`,
    )

    if (!confirmed) return

    setActionError('')
    setActionSuccess('')
    setSavingStatus(true)

    try {
      const updated = await api.changeClientStatus(client.id, status)
      onClientUpdated(updated)
      setActionSuccess(`Client status changed to ${updated.status}.`)
    } catch (error) {
      setActionError(getApiErrorMessage(error))
    } finally {
      setSavingStatus(false)
    }
  }

  return (
    <section className="client-result">
      {actionError && (
        <div className="module-alert module-alert-error" role="alert">
          <AlertCircle size={18} />
          <span>{actionError}</span>
        </div>
      )}

      {actionSuccess && (
        <div className="module-alert module-alert-success" role="status">
          <CheckCircle2 size={18} />
          <span>{actionSuccess}</span>
        </div>
      )}

      <div className="client-result-heading">
        <div>
          <p className="module-overline">CLIENT RECORD</p>
          <h2>{client.displayName}</h2>
          <span className="client-code">{client.clientCode}</span>
        </div>
        <span className={`status-pill ${
          client.status === 'ACTIVE' ? 'status-active' : 'status-inactive'
        }`}>
          <i />
          {client.status}
        </span>
      </div>

      <div className="client-identity-grid">
        <div><span>Client UUID</span><strong className="uuid-value">{client.id}</strong></div>
        <div><span>Created</span><strong>{formatDate(client.createdAt)}</strong></div>
        <div><span>Last updated</span><strong>{formatDate(client.updatedAt)}</strong></div>
      </div>

      <div className="client-management-actions">
        <div className="client-subheading">
          <UserPlus size={17} />
          <div><h3>Manage client</h3><p>Update the display name or account status</p></div>
        </div>

        <form className="client-name-edit" onSubmit={handleNameUpdate}>
          <div className="form-field">
            <label htmlFor="updated-client-name">Display name</label>
            <input
              id="updated-client-name"
              value={displayName}
              onChange={(event) => setDisplayName(event.target.value)}
              maxLength={120}
              required
              disabled={savingName || savingStatus}
            />
          </div>
          <button className="secondary-button" type="submit"
            disabled={savingName || savingStatus || displayName.trim() === client.displayName}>
            {savingName ? 'Saving...' : 'Save name'}
          </button>
        </form>

        <div className="client-status-actions">
          <span>Change status</span>
          <div>
            {(['ACTIVE', 'SUSPENDED', 'CLOSED'] as ClientStatus[]).map((status) => (
              <button
                key={status}
                type="button"
                className={client.status === status ? 'status-action-selected' : 'status-action'}
                disabled={savingName || savingStatus || client.status === status}
                onClick={() => handleStatusUpdate(status)}
              >
                {status}
              </button>
            ))}
          </div>
          <small>Status changes require confirmation before submission.</small>
        </div>
      </div>

      <div className="client-subheading">
        <ShieldCheck size={17} />
        <div><h3>Investment profile</h3><p>Risk preferences and portfolio constraints</p></div>
      </div>

      <div className="profile-grid">
        <div className="profile-item"><span>Risk tolerance</span><strong>{profile.riskTolerance.replace('_', ' ')}</strong></div>
        <div className="profile-item"><span>Investment objective</span><strong>{profile.investmentObjective.replaceAll('_', ' ')}</strong></div>
        <div className="profile-item"><span>Investment horizon</span><strong>{profile.investmentHorizonDays} days</strong></div>
        <div className="profile-item"><span>Base currency</span><strong>{profile.baseCurrency}</strong></div>
        <div className="profile-item"><span>Liquidity reserve</span><strong>{profile.baseCurrency} {formatValue(profile.liquidityReserve)}</strong></div>
        <div className="profile-item"><span>Maximum drawdown</span><strong>{formatValue(profile.maxDrawdownPct)}%</strong></div>
        <div className="profile-item"><span>Minimum cash</span><strong>{formatValue(profile.minimumCashPct)}%</strong></div>
        <div className="profile-item"><span>Single issuer limit</span><strong>{formatValue(profile.maxSingleIssuerExposurePct)}%</strong></div>
        <div className="profile-item"><span>Sector exposure limit</span><strong>{formatValue(profile.maxSectorExposurePct)}%</strong></div>
        <div className="profile-item"><span>Maximum duration</span><strong>{formatValue(profile.maxDurationYears)} years</strong></div>
      </div>

      <div className="client-subheading">
        <BriefcaseBusiness size={17} />
        <div><h3>Investment restrictions</h3><p>Restrictions returned by the backend</p></div>
      </div>

      {client.restrictions.length === 0 ? (
        <div className="client-no-restrictions">No investment restrictions are recorded for this client.</div>
      ) : (
        <div className="restriction-list">
          {client.restrictions.map((restriction) => (
            <div className="restriction-row" key={restriction.id}>
              <span className="restriction-type">{restriction.type}</span>
              <strong>{restriction.value}</strong>
              <span>{formatDate(restriction.createdAt)}</span>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}

export default function ClientsModule() {
  const [form, setForm] = useState<CreateClientRequest>(initialForm)
  const [lookupId, setLookupId] = useState('')
  const [client, setClient] = useState<Client | null>(null)
  const [loading, setLoading] = useState(false)
  const [lookupLoading, setLookupLoading] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [restrictionType, setRestrictionType] = useState<RestrictionType>('ISSUER')
  const [restrictionValue, setRestrictionValue] = useState('')

  function updateField<K extends keyof CreateClientRequest>(
    field: K,
    value: CreateClientRequest[K],
  ) {
    setForm((current) => ({ ...current, [field]: value }))
  }

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSuccess('')
    setLoading(true)

    try {
      const request: CreateClientRequest = {
        ...form,
        clientCode: form.clientCode.trim(),
        displayName: form.displayName.trim(),
        baseCurrency: form.baseCurrency.trim().toUpperCase(),
        restrictions: restrictionValue.trim()
          ? [{ type: restrictionType, value: restrictionValue.trim() }]
          : [],
      }

      const created = await api.createClient(request)
      setClient(created)
      setLookupId(created.id)
      setSuccess(`Client ${created.clientCode} was created successfully.`)
      setForm(initialForm)
      setRestrictionValue('')
    } catch (createError) {
      setError(getApiErrorMessage(createError))
    } finally {
      setLoading(false)
    }
  }

  async function handleLookup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSuccess('')
    setLookupLoading(true)

    try {
      const found = await api.getClient(lookupId.trim())
      setClient(found)
      setSuccess('Client record retrieved successfully.')
    } catch (lookupError) {
      setClient(null)
      setError(getApiErrorMessage(lookupError))
    } finally {
      setLookupLoading(false)
    }
  }

  return (
    <div className="clients-module">
      <div className="page-heading">
        <div>
          <p className="page-eyebrow">CLIENT OPERATIONS</p>
          <h1>Client management</h1>
          <p className="page-description">
            Register clients, retrieve investment profiles and inspect recorded restrictions.
          </p>
        </div>
      </div>

      {error && (
        <div className="module-alert module-alert-error" role="alert">
          <AlertCircle size={18} />
          <span>{error}</span>
        </div>
      )}

      {success && (
        <div className="module-alert module-alert-success" role="status">
          <CheckCircle2 size={18} />
          <span>{success}</span>
        </div>
      )}

      <div className="client-workflow-grid">
        <section className="data-panel client-form-panel">
          <div className="panel-heading">
            <div>
              <h2><UserPlus size={19} /> Register a client</h2>
              <p>Create a client and its investment profile</p>
            </div>
          </div>

          <form className="client-form" onSubmit={handleCreate}>
            <div className="form-section-title">Client information</div>

            <div className="form-field">
              <label htmlFor="client-code">Client code</label>
              <input
                id="client-code"
                value={form.clientCode}
                onChange={(event) => updateField('clientCode', event.target.value)}
                maxLength={32}
                pattern="[A-Za-z0-9_-]+"
                placeholder="e.g. CLIENT_001"
                required
                disabled={loading}
              />
              <small>Maximum 32 characters; letters, numbers, underscores and hyphens.</small>
            </div>

            <div className="form-field">
              <label htmlFor="client-name">Display name</label>
              <input
                id="client-name"
                value={form.displayName}
                onChange={(event) => updateField('displayName', event.target.value)}
                maxLength={120}
                placeholder="Client or organisation name"
                required
                disabled={loading}
              />
            </div>

            <div className="form-section-title">Investment preferences</div>

            <div className="form-two-columns">
              <div className="form-field">
                <label htmlFor="risk-tolerance">Risk tolerance</label>
                <select
                  id="risk-tolerance"
                  value={form.riskTolerance}
                  onChange={(event) => updateField('riskTolerance', event.target.value as RiskTolerance)}
                  disabled={loading}
                >
                  {riskLevels.map((level) => <option key={level.value} value={level.value}>{level.label}</option>)}
                </select>
              </div>

              <div className="form-field">
                <label htmlFor="investment-objective">Investment objective</label>
                <select
                  id="investment-objective"
                  value={form.investmentObjective}
                  onChange={(event) => updateField('investmentObjective', event.target.value as InvestmentObjective)}
                  disabled={loading}
                >
                  {objectives.map((objective) => <option key={objective.value} value={objective.value}>{objective.label}</option>)}
                </select>
              </div>
            </div>

            <div className="form-two-columns">
              <div className="form-field">
                <label htmlFor="horizon">Investment horizon (days)</label>
                <input id="horizon" type="number" min="1" step="1" required value={form.investmentHorizonDays}
                  onChange={(event) => updateField('investmentHorizonDays', Number(event.target.value))} disabled={loading} />
              </div>
              <div className="form-field">
                <label htmlFor="currency">Base currency</label>
                <input id="currency" value={form.baseCurrency} maxLength={3} minLength={3} pattern="[A-Za-z]{3}" required
                  onChange={(event) => updateField('baseCurrency', event.target.value.toUpperCase())} disabled={loading} />
              </div>
            </div>

            <div className="form-field">
              <label htmlFor="liquidity-reserve">Liquidity reserve (currency units)</label>
              <input id="liquidity-reserve" type="number" min="0" step="0.01" required value={form.liquidityReserve}
                onChange={(event) => updateField('liquidityReserve', Number(event.target.value))} disabled={loading} />
            </div>

            <div className="form-section-title">Risk and exposure limits</div>

            <div className="form-two-columns">
              <div className="form-field">
                <label htmlFor="max-drawdown">Maximum drawdown (%)</label>
                <input id="max-drawdown" type="number" min="0" max="100" step="0.01" required value={form.maxDrawdownPct}
                  onChange={(event) => updateField('maxDrawdownPct', Number(event.target.value))} disabled={loading} />
              </div>
              <div className="form-field">
                <label htmlFor="minimum-cash">Minimum cash (%)</label>
                <input id="minimum-cash" type="number" min="0" max="100" step="0.01" required value={form.minimumCashPct}
                  onChange={(event) => updateField('minimumCashPct', Number(event.target.value))} disabled={loading} />
              </div>
              <div className="form-field">
                <label htmlFor="issuer-limit">Single issuer limit (%)</label>
                <input id="issuer-limit" type="number" min="0" max="100" step="0.01" required value={form.maxSingleIssuerExposurePct}
                  onChange={(event) => updateField('maxSingleIssuerExposurePct', Number(event.target.value))} disabled={loading} />
              </div>
              <div className="form-field">
                <label htmlFor="sector-limit">Sector exposure limit (%)</label>
                <input id="sector-limit" type="number" min="0" max="100" step="0.01" required value={form.maxSectorExposurePct}
                  onChange={(event) => updateField('maxSectorExposurePct', Number(event.target.value))} disabled={loading} />
              </div>
            </div>

            <div className="form-field">
              <label htmlFor="duration-limit">Maximum duration (years)</label>
              <input id="duration-limit" type="number" min="0.01" step="0.01" required value={form.maxDurationYears}
                onChange={(event) => updateField('maxDurationYears', Number(event.target.value))} disabled={loading} />
            </div>

            <div className="form-section-title">Optional investment restriction</div>

            <div className="form-two-columns">
              <div className="form-field">
                <label htmlFor="restriction-type">Restriction type</label>
                <select id="restriction-type" value={restrictionType}
                  onChange={(event) => setRestrictionType(event.target.value as RestrictionType)} disabled={loading}>
                  {restrictionTypes.map((type) => <option key={type.value} value={type.value}>{type.label}</option>)}
                </select>
              </div>
              <div className="form-field">
                <label htmlFor="restriction-value">Restricted value</label>
                <input id="restriction-value" value={restrictionValue} maxLength={120}
                  onChange={(event) => setRestrictionValue(event.target.value)}
                  placeholder="Leave blank for none" disabled={loading} />
              </div>
            </div>

            <button className="primary-button client-submit" type="submit" disabled={loading}>
              {loading ? <><span className="button-spinner" /> Creating client...</> : <><UserPlus size={17} /> Create client</>}
            </button>
          </form>
        </section>

        <div className="client-lookup-column">
          <section className="data-panel client-lookup-panel">
            <div className="panel-heading">
              <div>
                <h2><Search size={19} /> Find a client</h2>
                <p>Retrieve an existing record using its UUID</p>
              </div>
            </div>

            <form className="client-lookup-form" onSubmit={handleLookup}>
              <div className="form-field">
                <label htmlFor="client-lookup-id">Client UUID</label>
                <input id="client-lookup-id" value={lookupId}
                  onChange={(event) => setLookupId(event.target.value)}
                  placeholder="Paste client UUID"
                  required disabled={lookupLoading} />
              </div>
              <button className="secondary-button" type="submit" disabled={lookupLoading}>
                {lookupLoading ? <><span className="button-spinner" /> Searching...</> : <><Search size={16} /> Retrieve client</>}
              </button>
            </form>
          </section>

          {client ? (
            <ClientDetails
  key={client.id}
  client={client}
  onClientUpdated={setClient}
/>
          ) : (
            <section className="client-empty-panel">
              <div className="empty-icon"><ArrowDownToLine size={22} /></div>
              <strong>No client selected</strong>
              <span>Create a client or retrieve an existing record to inspect its profile and restrictions here.</span>
            </section>
          )}

          <div className="client-module-note">
            <ShieldCheck size={16} />
            <span>Client information is retrieved from the authenticated backend. This screen does not display fabricated client records or totals.</span>
          </div>
        </div>
      </div>
    </div>
  )
}
