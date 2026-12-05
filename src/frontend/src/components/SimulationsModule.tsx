import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  Activity,
  AlertCircle,
  CalendarDays,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock3,
  Hash,
  LoaderCircle,
  Play,
  RefreshCw,
  Search,
  ShieldAlert,
  XCircle,
} from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client'
import type { CreateSimulationRequest, Page, SimulationRun, SimulationStatus } from '../types/api'

const PAGE_SIZE = 10

function localDateValue() {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function formatDate(value: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString(undefined, {
      year: 'numeric',
      month: 'short',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    })
}

function statusLabel(status: SimulationStatus) {
  return status.charAt(0) + status.slice(1).toLowerCase()
}

function StatusIcon({ status }: { status: SimulationStatus }) {
  if (status === 'COMPLETED') return <CheckCircle2 size={14} />
  if (status === 'FAILED') return <XCircle size={14} />
  if (status === 'RUNNING') return <LoaderCircle size={14} className="simulation-spin" />
  if (status === 'PAUSED') return <Clock3 size={14} />
  return <Activity size={14} />
}

export default function SimulationsModule() {
  const [startDate, setStartDate] = useState(localDateValue)
  const [totalDays, setTotalDays] = useState('30')
  const [randomSeed, setRandomSeed] = useState('42')
  const [runsPage, setRunsPage] = useState<Page<SimulationRun> | null>(null)
  const [pageNumber, setPageNumber] = useState(0)
  const [selectedRun, setSelectedRun] = useState<SimulationRun | null>(null)
  const [lookupId, setLookupId] = useState('')
  const [loading, setLoading] = useState(true)
  const [creating, setCreating] = useState(false)
  const [refreshing, setRefreshing] = useState(false)
  const [lookingUp, setLookingUp] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const loadRuns = useCallback(async (page: number) => {
    try {
      const result = await api.getSimulations(page, PAGE_SIZE)
      setRunsPage(result)
      setPageNumber(result.number)
    } catch (loadError) {
      setError(getApiErrorMessage(loadError))
    } finally {
      setLoading(false)
      setRefreshing(false)
    }
  }, [])

    useEffect(() => {
    let cancelled = false

    api.getSimulations(pageNumber, PAGE_SIZE)
      .then((result) => {
        if (cancelled) return
        setRunsPage(result)
        setPageNumber(result.number)
      })
      .catch((loadError: unknown) => {
        if (!cancelled) {
          setError(getApiErrorMessage(loadError))
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false)
        }
      })

    return () => {
      cancelled = true
    }
  }, [pageNumber])

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSuccess('')

    const days = Number(totalDays)
    const seed = Number(randomSeed)

    if (!Number.isInteger(days) || days < 1 || days > 730) {
      setError('Simulation duration must be a whole number between 1 and 730 days.')
      return
    }

    if (!Number.isSafeInteger(seed)) {
      setError('Random seed must be a valid whole number.')
      return
    }

    const request: CreateSimulationRequest = {
      startDate,
      totalDays: days,
      randomSeed: seed,
    }

    setCreating(true)
    try {
      const created = await api.createSimulation(request)
      setSelectedRun(created)
      setLookupId(created.id)
      setSuccess(`Simulation ${created.id} finished with status ${statusLabel(created.status)}.`)
      setPageNumber(0)
      const result = await api.getSimulations(0, PAGE_SIZE)
      setRunsPage(result)
      setPageNumber(result.number)
    } catch (createError) {
      setError(getApiErrorMessage(createError))
    } finally {
      setCreating(false)
    }
  }

  async function handleLookup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!lookupId.trim()) {
      setError('Enter a simulation ID to search.')
      return
    }

    setLookingUp(true)
    setError('')
    setSuccess('')
    try {
      const result = await api.getSimulation(lookupId.trim())
      setSelectedRun(result)
      setSuccess('Simulation details loaded.')
    } catch (lookupError) {
      setSelectedRun(null)
      setError(getApiErrorMessage(lookupError))
    } finally {
      setLookingUp(false)
    }
  }

  async function handleSelectRun(run: SimulationRun) {
    setSelectedRun(run)
    setLookupId(run.id)
    setError('')
    try {
      const latest = await api.getSimulation(run.id)
      setSelectedRun(latest)
    } catch (selectError) {
      setError(getApiErrorMessage(selectError))
    }
  }

  const runs = runsPage?.content ?? []
  const progress = selectedRun
    ? Math.min(100, Math.round((selectedRun.currentDay / Math.max(1, selectedRun.totalDays)) * 100))
    : 0

  return (
    <div className="simulation-module">
      <div className="page-heading simulation-heading">
        <div>
          <p className="page-eyebrow">AUTONOMOUS OPERATIONS</p>
          <h1>Simulation centre</h1>
          <p className="page-description">
            Launch deterministic portfolio simulations and inspect their execution status.
          </p>
        </div>
        <button
          className="secondary-button"
          type="button"
          onClick={() => {
            setError('')
            setRefreshing(true)
            void loadRuns(pageNumber)
          }}
          disabled={refreshing || creating}
        >
          <RefreshCw size={15} className={refreshing ? 'simulation-spin' : ''} />
          Refresh history
        </button>
      </div>

      {error && (
        <div className="simulation-alert simulation-alert-error" role="alert">
          <AlertCircle size={17} />
          <span>{error}</span>
        </div>
      )}
      {success && (
        <div className="simulation-alert simulation-alert-success" role="status">
          <CheckCircle2 size={17} />
          <span>{success}</span>
        </div>
      )}

      <div className="simulation-layout">
        <section className="data-panel simulation-create-panel">
          <div className="panel-heading">
            <div>
              <h2>Configure simulation</h2>
              <p>Define the simulation window and deterministic seed</p>
            </div>
            <div className="simulation-panel-icon"><Play size={18} /></div>
          </div>

          <form className="simulation-form" onSubmit={handleCreate}>
            <label className="simulation-field">
              <span>Simulation start date</span>
              <div className="simulation-input-wrap">
                <CalendarDays size={16} />
                <input
                  type="date"
                  value={startDate}
                  onChange={(event) => setStartDate(event.target.value)}
                  required
                />
              </div>
              <small>The first date in the simulated period.</small>
            </label>

            <label className="simulation-field">
              <span>Duration</span>
              <div className="simulation-input-wrap">
                <Activity size={16} />
                <input
                  type="number"
                  min="1"
                  max="730"
                  step="1"
                  value={totalDays}
                  onChange={(event) => setTotalDays(event.target.value)}
                  required
                />
                <span className="simulation-input-suffix">days</span>
              </div>
              <small>Choose between 1 and 730 simulated days.</small>
            </label>

            <label className="simulation-field">
              <span>Random seed</span>
              <div className="simulation-input-wrap">
                <Hash size={16} />
                <input
                  type="number"
                  step="1"
                  value={randomSeed}
                  onChange={(event) => setRandomSeed(event.target.value)}
                  required
                />
              </div>
              <small>Use the same seed to reproduce a run.</small>
            </label>

            <div className="simulation-run-note">
              <ShieldAlert size={16} />
              <span>Simulation creation runs through the backend and may take time for longer periods.</span>
            </div>

            <button className="primary-button simulation-submit" type="submit" disabled={creating}>
              {creating ? <LoaderCircle size={16} className="simulation-spin" /> : <Play size={16} />}
              {creating ? 'Running simulation…' : 'Run simulation'}
            </button>
          </form>
        </section>

        <section className="data-panel simulation-history-panel">
          <div className="panel-heading">
            <div>
              <h2>Simulation history</h2>
              <p>Previously submitted simulation runs</p>
            </div>
            <span className="simulation-count">{runsPage?.totalElements ?? 0} runs</span>
          </div>

          {loading ? (
            <div className="simulation-empty">
              <LoaderCircle size={22} className="simulation-spin" />
              <span>Loading simulation history…</span>
            </div>
          ) : runs.length === 0 ? (
            <div className="simulation-empty">
              <div className="empty-icon"><Activity size={22} /></div>
              <strong>No simulation runs found</strong>
              <span>Create a simulation to see its execution record here.</span>
            </div>
          ) : (
            <div className="simulation-run-list">
              {runs.map((run) => (
                <button
                  className={`simulation-run-row ${selectedRun?.id === run.id ? 'simulation-run-selected' : ''}`}
                  type="button"
                  key={run.id}
                  onClick={() => void handleSelectRun(run)}
                >
                  <span className={`simulation-status simulation-status-${run.status.toLowerCase()}`}>
                    <StatusIcon status={run.status} />
                    {statusLabel(run.status)}
                  </span>
                  <span className="simulation-run-main">
                    <strong>{run.startDate}</strong>
                    <small>{run.totalDays} days · Seed {run.randomSeed}</small>
                  </span>
                  <span className="simulation-run-progress">
                    <strong>{run.currentDay}/{run.totalDays}</strong>
                    <small>days processed</small>
                  </span>
                  <ChevronRight size={16} className="simulation-row-chevron" />
                </button>
              ))}
            </div>
          )}

          <div className="simulation-pagination">
            <span>
              Page {runsPage ? runsPage.number + 1 : 1} of {Math.max(1, runsPage?.totalPages ?? 1)}
            </span>
            <div>
              <button
                type="button"
                className="simulation-page-button"
                disabled={!runsPage || runsPage.first || refreshing}
                onClick={() => setPageNumber((current) => Math.max(0, current - 1))}
                aria-label="Previous page"
              >
                <ChevronLeft size={16} />
              </button>
              <button
                type="button"
                className="simulation-page-button"
                disabled={!runsPage || runsPage.last || refreshing}
                onClick={() => setPageNumber((current) => current + 1)}
                aria-label="Next page"
              >
                <ChevronRight size={16} />
              </button>
            </div>
          </div>
        </section>
      </div>

      <section className="data-panel simulation-detail-panel">
        <div className="panel-heading">
          <div>
            <h2>Run details</h2>
            <p>Inspect a simulation by selecting it from history or searching its ID</p>
          </div>
        </div>

        <form className="simulation-lookup-form" onSubmit={handleLookup}>
          <div className="simulation-input-wrap">
            <Search size={16} />
            <input
              type="text"
              value={lookupId}
              onChange={(event) => setLookupId(event.target.value)}
              placeholder="Enter simulation UUID"
              aria-label="Simulation UUID"
            />
          </div>
          <button className="secondary-button" type="submit" disabled={lookingUp || !lookupId.trim()}>
            {lookingUp ? <LoaderCircle size={15} className="simulation-spin" /> : <Search size={15} />}
            Find run
          </button>
        </form>

        {selectedRun ? (
          <div className="simulation-detail-content">
            <div className="simulation-detail-top">
              <div>
                <span className={`simulation-status simulation-status-${selectedRun.status.toLowerCase()}`}>
                  <StatusIcon status={selectedRun.status} />
                  {statusLabel(selectedRun.status)}
                </span>
                <strong className="simulation-detail-id">{selectedRun.id}</strong>
              </div>
              <span className="simulation-detail-date">Created {formatDate(selectedRun.createdAt)}</span>
            </div>

            <div className="simulation-progress-block">
              <div className="simulation-progress-label">
                <span>Execution progress</span>
                <strong>{selectedRun.currentDay} of {selectedRun.totalDays} days · {progress}%</strong>
              </div>
              <div className="simulation-progress-track">
                <div className="simulation-progress-fill" style={{ width: `${progress}%` }} />
              </div>
            </div>

            <div className="simulation-detail-grid">
              <div><span>Start date</span><strong>{selectedRun.startDate}</strong></div>
              <div><span>Total duration</span><strong>{selectedRun.totalDays} days</strong></div>
              <div><span>Random seed</span><strong>{selectedRun.randomSeed}</strong></div>
              <div><span>Started at</span><strong>{formatDate(selectedRun.startedAt)}</strong></div>
              <div><span>Completed at</span><strong>{formatDate(selectedRun.completedAt)}</strong></div>
              <div><span>Current day</span><strong>{selectedRun.currentDay}</strong></div>
            </div>

            {selectedRun.failureCode && (
              <div className="simulation-failure">
                <strong>Failure: {selectedRun.failureCode}</strong>
                <span>{selectedRun.failureMessage || 'No additional failure details were provided.'}</span>
              </div>
            )}
          </div>
        ) : (
          <div className="simulation-detail-empty">
            <Search size={20} />
            <span>Select a simulation run or search by UUID to inspect its details.</span>
          </div>
        )}
      </section>
    </div>
  )
}
