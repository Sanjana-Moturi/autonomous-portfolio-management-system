import { useEffect, useMemo, useState } from 'react'
import {
  AlertCircle,
  CheckCircle2,
  Clock3,
  FileCheck2,
  RefreshCw,
  Search,
  ShieldAlert,
  ShieldCheck,
  XCircle,
} from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client'
import type {
  ComplianceDecision,
  Page,
  RiskAssessment,
  RiskLevel,
} from '../types/api'

type View = 'risk' | 'compliance'

const PAGE_SIZE = 25
const EMPTY_ASSESSMENTS: RiskAssessment[] = []
const EMPTY_DECISIONS: ComplianceDecision[] = []
const riskOrder: RiskLevel[] = ['CRITICAL', 'HIGH', 'MODERATE', 'LOW']

function formatDate(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString()
}

function shortId(value: string): string {
  return `${value.slice(0, 8)}…${value.slice(-4)}`
}

function formatMetricType(value: string): string {
  return value
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ')
}

function formatNumber(value: number): string {
  return new Intl.NumberFormat('en-IN', {
    maximumFractionDigits: 4,
  }).format(value)
}

function formatPageRange<T>(page: Page<T> | null): string {
  if (!page || page.totalElements === 0) return '0 records'

  const start = page.number * page.size + 1
  const end = start + page.numberOfElements - 1

  return `${start.toLocaleString('en-IN')}–${end.toLocaleString('en-IN')} of ${page.totalElements.toLocaleString('en-IN')}`
}

function RiskBadge({ level }: { level: RiskLevel }) {
  return (
    <span className={`risk-level-badge risk-level-${level.toLowerCase()}`}>
      <i />
      {level}
    </span>
  )
}

function ComplianceBadge({ status }: { status: ComplianceDecision['status'] }) {
  return (
    <span className={`compliance-status-badge compliance-status-${status.toLowerCase()}`}>
      {status === 'APPROVED' ? <CheckCircle2 size={13} /> : <XCircle size={13} />}
      {status}
    </span>
  )
}

export default function RiskComplianceModule() {
  const [view, setView] = useState<View>('risk')
  const [riskPage, setRiskPage] = useState(0)
  const [compliancePage, setCompliancePage] = useState(0)
  const [riskData, setRiskData] = useState<Page<RiskAssessment> | null>(null)
  const [complianceData, setComplianceData] = useState<Page<ComplianceDecision> | null>(null)
  const [selectedAssessmentId, setSelectedAssessmentId] = useState('')
  const [selectedDecisionId, setSelectedDecisionId] = useState('')
  const [search, setSearch] = useState('')
  const [riskLoading, setRiskLoading] = useState(true)
  const [complianceLoading, setComplianceLoading] = useState(true)
  const loading = view === 'risk' ? riskLoading : complianceLoading
  const [refreshing, setRefreshing] = useState(false)
  const [error, setError] = useState('')

  const assessments = riskData?.content ?? EMPTY_ASSESSMENTS
  const decisions = complianceData?.content ?? EMPTY_DECISIONS

  useEffect(() => {
    let cancelled = false

    api.getRiskAssessments(riskPage, PAGE_SIZE)
      .then((nextRiskData) => {
        if (cancelled) return
        setRiskData(nextRiskData)
        setSelectedAssessmentId((current) =>
          nextRiskData.content.some((item) => item.id === current)
            ? current
            : (nextRiskData.content[0]?.id ?? ''),
        )
      })
      .catch((loadError: unknown) => {
        if (!cancelled) setError(getApiErrorMessage(loadError))
      })
      .finally(() => {
        if (!cancelled) setRiskLoading(false)
      })

    return () => {
      cancelled = true
    }
  }, [riskPage])

  useEffect(() => {
    let cancelled = false

    api.getComplianceDecisions(compliancePage, PAGE_SIZE)
      .then((nextComplianceData) => {
        if (cancelled) return
        setComplianceData(nextComplianceData)
        setSelectedDecisionId((current) =>
          nextComplianceData.content.some((item) => item.id === current)
            ? current
            : (nextComplianceData.content[0]?.id ?? ''),
        )
      })
      .catch((loadError: unknown) => {
        if (!cancelled) setError(getApiErrorMessage(loadError))
      })
      .finally(() => {
        if (!cancelled) setComplianceLoading(false)
      })

    return () => {
      cancelled = true
    }
  }, [compliancePage])
  const selectedAssessment = useMemo(
    () => assessments.find((item) => item.id === selectedAssessmentId) ?? null,
    [assessments, selectedAssessmentId],
  )

  const selectedDecision = useMemo(
    () => decisions.find((item) => item.id === selectedDecisionId) ?? null,
    [decisions, selectedDecisionId],
  )

  const filteredAssessments = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return assessments

    return assessments.filter((item) =>
      [
        item.id,
        item.portfolioId,
        item.clientId,
        item.overallRiskLevel,
        ...item.metrics.map((metric) => metric.type),
      ].some((value) => value.toLowerCase().includes(query)),
    )
  }, [assessments, search])

  const filteredDecisions = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return decisions

    return decisions.filter((item) =>
      [
        item.id,
        item.portfolioId,
        item.clientId,
        item.instrumentId,
        item.status,
        item.tradeSide,
        ...item.violations.map((violation) => violation.code),
        ...item.violations.map((violation) => violation.message),
      ].some((value) => value.toLowerCase().includes(query)),
    )
  }, [decisions, search])

  const riskCounts = useMemo(
    () => riskOrder.map((level) => ({
      level,
      count: assessments.filter((item) => item.overallRiskLevel === level).length,
    })),
    [assessments],
  )

  const approvedCount = decisions.filter((item) => item.status === 'APPROVED').length
  const rejectedCount = decisions.filter((item) => item.status === 'REJECTED').length
  const violationCount = decisions.reduce(
    (total, item) => total + item.violations.length,
    0,
  )

  async function refreshData() {
    setRefreshing(true)
    setError('')

    try {
      const [nextRiskData, nextComplianceData] = await Promise.all([
        api.getRiskAssessments(riskPage, PAGE_SIZE),
        api.getComplianceDecisions(compliancePage, PAGE_SIZE),
      ])

      setRiskData(nextRiskData)
      setComplianceData(nextComplianceData)

      if (!nextRiskData.content.some((item) => item.id === selectedAssessmentId)) {
        setSelectedAssessmentId(nextRiskData.content[0]?.id ?? '')
      }

      if (!nextComplianceData.content.some((item) => item.id === selectedDecisionId)) {
        setSelectedDecisionId(nextComplianceData.content[0]?.id ?? '')
      }
    } catch (refreshError) {
      setError(getApiErrorMessage(refreshError))
    } finally {
      setRefreshing(false)
    }
  }

  function changeSearch(value: string) {
    setSearch(value)

    if (view === 'risk') {
      setRiskPage(0)
    } else {
      setCompliancePage(0)
    }
  }

  function changeView(nextView: View) {
    setView(nextView)
    setSearch('')
  }

  const riskTotalPages = Math.max(riskData?.totalPages ?? 0, 1)
  const complianceTotalPages = Math.max(complianceData?.totalPages ?? 0, 1)

  return (
    <section className="risk-compliance-module">
      <div className="page-heading risk-compliance-heading">
        <div>
          <p className="page-eyebrow">GOVERNANCE AND OVERSIGHT</p>
          <h1>Risk &amp; compliance</h1>
          <p className="page-description">
            Review persisted portfolio risk assessments and trade suitability decisions.
          </p>
        </div>
        <button
          className="secondary-button"
          onClick={() => void refreshData()}
          disabled={refreshing || loading}
        >
          <RefreshCw size={15} className={refreshing ? 'risk-spin' : ''} />
          Refresh records
        </button>
      </div>

      {error && (
        <div className="risk-alert risk-alert-error" role="alert">
          <AlertCircle size={17} />
          <span>{error}</span>
        </div>
      )}

      <div className="risk-summary-grid">
        <article className="risk-summary-card">
          <div className="risk-summary-top">
            <span>Risk assessments</span>
            <div className="risk-summary-icon"><ShieldCheck size={18} /></div>
          </div>
          <strong>{loading ? '—' : (riskData?.totalElements ?? 0).toLocaleString('en-IN')}</strong>
          <span className="risk-summary-foot">Total persisted assessment records</span>
        </article>

        <article className="risk-summary-card">
          <div className="risk-summary-top">
            <span>Approved decisions</span>
            <div className="risk-summary-icon risk-summary-positive"><CheckCircle2 size={18} /></div>
          </div>
          <strong>{loading ? '—' : approvedCount}</strong>
          <span className="risk-summary-foot">Approved on the loaded page</span>
        </article>

        <article className="risk-summary-card">
          <div className="risk-summary-top">
            <span>Rejected decisions</span>
            <div className="risk-summary-icon risk-summary-negative"><ShieldAlert size={18} /></div>
          </div>
          <strong>{loading ? '—' : rejectedCount}</strong>
          <span className="risk-summary-foot">Rejected on the loaded page</span>
        </article>

        <article className="risk-summary-card">
          <div className="risk-summary-top">
            <span>Recorded violations</span>
            <div className="risk-summary-icon risk-summary-warning"><AlertCircle size={18} /></div>
          </div>
          <strong>{loading ? '—' : violationCount}</strong>
          <span className="risk-summary-foot">Violations on the loaded page</span>
        </article>
      </div>

      <div className="risk-content-panel">
        <div className="risk-panel-header">
          <div>
            <h2>Governance records</h2>
            <p>Explore assessment history and compliance outcomes</p>
          </div>
          <div className="risk-view-switch" role="tablist" aria-label="Governance record type">
            <button
              type="button"
              role="tab"
              aria-selected={view === 'risk'}
              className={view === 'risk' ? 'risk-view-active' : ''}
              onClick={() => changeView('risk')}
            >
              <ShieldCheck size={15} />
              Risk assessments
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={view === 'compliance'}
              className={view === 'compliance' ? 'risk-view-active' : ''}
              onClick={() => changeView('compliance')}
            >
              <FileCheck2 size={15} />
              Compliance decisions
            </button>
          </div>
        </div>

        <div className="risk-search-row">
          <div className="risk-search">
            <Search size={16} />
            <input
              type="search"
              value={search}
              onChange={(event) => changeSearch(event.target.value)}
              placeholder={
                view === 'risk'
                  ? 'Search this page: assessment, portfolio, client or risk'
                  : 'Search this page: decision, portfolio, client or violation'
              }
              aria-label="Search loaded governance records"
            />
          </div>
          <span className="risk-record-count">
            {view === 'risk'
              ? `${filteredAssessments.length} shown | ${formatPageRange(riskData)}`
              : `${filteredDecisions.length} shown | ${formatPageRange(complianceData)}`}
          </span>
        </div>

        {loading ? (
          <div className="risk-loading">
            <span className="risk-loading-spinner" />
            <span>Loading governance records…</span>
          </div>
        ) : view === 'risk' ? (
          <div className="risk-record-layout">
            <div className="risk-record-list">
              {riskCounts.every((item) => item.count === 0) ? (
                <div className="risk-distribution-empty">
                  No risk assessments are available on this page.
                </div>
              ) : (
                <div className="risk-distribution">
                  <div className="risk-distribution-title">
                    Overall risk distribution (current page)
                  </div>
                  {riskCounts.map(({ level, count }) => (
                    <div className="risk-distribution-row" key={level}>
                      <RiskBadge level={level} />
                      <div className="risk-distribution-track">
                        <span
                          className={`risk-distribution-fill risk-fill-${level.toLowerCase()}`}
                          style={{
                            width: `${assessments.length ? (count / assessments.length) * 100 : 0}%`,
                          }}
                        />
                      </div>
                      <strong>{count}</strong>
                    </div>
                  ))}
                </div>
              )}

              <div className="risk-list-heading">Assessment history</div>
              {filteredAssessments.length === 0 ? (
                <div className="risk-empty-state">
                  {assessments.length === 0
                    ? 'No risk assessment records are available on this page.'
                    : 'No assessments on this page match your search.'}
                </div>
              ) : (
                <div className="risk-record-items">
                  {filteredAssessments.map((assessment) => (
                    <button
                      type="button"
                      key={assessment.id}
                      className={`risk-record-item ${selectedAssessmentId === assessment.id ? 'risk-record-selected' : ''}`}
                      onClick={() => setSelectedAssessmentId(assessment.id)}
                    >
                      <div className="risk-record-item-top">
                        <span>{shortId(assessment.id)}</span>
                        <RiskBadge level={assessment.overallRiskLevel} />
                      </div>
                      <div className="risk-record-item-meta">
                        <span>Portfolio {shortId(assessment.portfolioId)}</span>
                        <span>{assessment.metrics.length} metrics</span>
                      </div>
                      <div className="risk-record-item-date">
                        <Clock3 size={12} />
                        {formatDate(assessment.assessedAt)}
                      </div>
                    </button>
                  ))}
                </div>
              )}

              <div className="risk-pagination">
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => { setRiskLoading(true); setError(''); setRiskPage((current) => Math.max(0, current - 1)) }}
                  disabled={riskPage === 0 || loading}
                >
                  Previous
                </button>
                <span>
                  Page {Math.min(riskPage + 1, riskTotalPages)} of {riskTotalPages}
                </span>
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => { setRiskLoading(true); setError(''); setRiskPage((current) => current + 1) }}
                  disabled={riskPage + 1 >= riskTotalPages || loading}
                >
                  Next
                </button>
              </div>
            </div>

            <div className="risk-detail-panel">
              {selectedAssessment ? (
                <>
                  <div className="risk-detail-heading">
                    <div>
                      <span className="risk-detail-eyebrow">RISK ASSESSMENT</span>
                      <h3>Assessment details</h3>
                    </div>
                    <RiskBadge level={selectedAssessment.overallRiskLevel} />
                  </div>

                  <div className="risk-detail-identifiers">
                    <div><span>Assessment ID</span><strong>{selectedAssessment.id}</strong></div>
                    <div><span>Portfolio ID</span><strong>{selectedAssessment.portfolioId}</strong></div>
                    <div><span>Client ID</span><strong>{selectedAssessment.clientId}</strong></div>
                    <div><span>Assessed at</span><strong>{formatDate(selectedAssessment.assessedAt)}</strong></div>
                  </div>

                  <div className="risk-metrics-heading">
                    <h4>Recorded risk metrics</h4>
                    <span>{selectedAssessment.metrics.length} metrics</span>
                  </div>

                  {selectedAssessment.metrics.length === 0 ? (
                    <div className="risk-empty-state">This assessment contains no metric records.</div>
                  ) : (
                    <div className="risk-metric-list">
                      {selectedAssessment.metrics.map((metric) => (
                        <article className="risk-metric-card" key={metric.type}>
                          <div className="risk-metric-card-top">
                            <strong>{formatMetricType(metric.type)}</strong>
                            <RiskBadge level={metric.riskLevel} />
                          </div>
                          <div className="risk-metric-value">{formatNumber(metric.value)}</div>
                          <p>{metric.description}</p>
                          <span>Measured {formatDate(metric.measuredAt)}</span>
                        </article>
                      ))}
                    </div>
                  )}
                </>
              ) : (
                <div className="risk-detail-empty">
                  <ShieldCheck size={27} />
                  <strong>Select a risk assessment</strong>
                  <span>Choose a record from the history to inspect its metrics and identifiers.</span>
                </div>
              )}
            </div>
          </div>
        ) : (
          <div className="risk-record-layout">
            <div className="risk-record-list">
              {filteredDecisions.length === 0 ? (
                <div className="risk-empty-state">
                  {decisions.length === 0
                    ? 'No compliance decisions are available on this page.'
                    : 'No decisions on this page match your search.'}
                </div>
              ) : (
                <div className="risk-record-items">
                  {filteredDecisions.map((decision) => (
                    <button
                      type="button"
                      key={decision.id}
                      className={`risk-record-item ${selectedDecisionId === decision.id ? 'risk-record-selected' : ''}`}
                      onClick={() => setSelectedDecisionId(decision.id)}
                    >
                      <div className="risk-record-item-top">
                        <span>{shortId(decision.id)}</span>
                        <ComplianceBadge status={decision.status} />
                      </div>
                      <div className="risk-record-item-meta">
                        <span>{decision.tradeSide} | {formatNumber(decision.quantity)}</span>
                        <span>{decision.violations.length} violations</span>
                      </div>
                      <div className="risk-record-item-date">
                        <Clock3 size={12} />
                        {formatDate(decision.evaluatedAt)}
                      </div>
                    </button>
                  ))}
                </div>
              )}

              <div className="risk-pagination">
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => { setComplianceLoading(true); setError(''); setCompliancePage((current) => Math.max(0, current - 1)) }}
                  disabled={compliancePage === 0 || loading}
                >
                  Previous
                </button>
                <span>
                  Page {Math.min(compliancePage + 1, complianceTotalPages)} of {complianceTotalPages}
                </span>
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => { setComplianceLoading(true); setError(''); setCompliancePage((current) => current + 1) }}
                  disabled={compliancePage + 1 >= complianceTotalPages || loading}
                >
                  Next
                </button>
              </div>
            </div>

            <div className="risk-detail-panel">
              {selectedDecision ? (
                <>
                  <div className="risk-detail-heading">
                    <div>
                      <span className="risk-detail-eyebrow">COMPLIANCE DECISION</span>
                      <h3>Decision details</h3>
                    </div>
                    <ComplianceBadge status={selectedDecision.status} />
                  </div>

                  <div className="risk-detail-identifiers">
                    <div><span>Decision ID</span><strong>{selectedDecision.id}</strong></div>
                    <div><span>Portfolio ID</span><strong>{selectedDecision.portfolioId}</strong></div>
                    <div><span>Client ID</span><strong>{selectedDecision.clientId}</strong></div>
                    <div><span>Instrument ID</span><strong>{selectedDecision.instrumentId}</strong></div>
                    <div><span>Evaluated at</span><strong>{formatDate(selectedDecision.evaluatedAt)}</strong></div>
                  </div>

                  <div className="risk-trade-summary">
                    <div><span>Trade side</span><strong>{selectedDecision.tradeSide}</strong></div>
                    <div><span>Quantity</span><strong>{formatNumber(selectedDecision.quantity)}</strong></div>
                    <div><span>Proposed price</span><strong>{formatNumber(selectedDecision.proposedPrice)}</strong></div>
                  </div>

                  <div className="risk-metrics-heading">
                    <h4>Compliance violations</h4>
                    <span>{selectedDecision.violations.length} recorded</span>
                  </div>

                  {selectedDecision.violations.length === 0 ? (
                    <div className="risk-compliance-clear">
                      <CheckCircle2 size={18} />
                      <div>
                        <strong>No violations recorded</strong>
                        <span>This decision was approved without recorded violations.</span>
                      </div>
                    </div>
                  ) : (
                    <div className="risk-violation-list">
                      {selectedDecision.violations.map((violation, index) => (
                        <article className="risk-violation-card" key={`${violation.code}-${index}`}>
                          <div><AlertCircle size={16} /><strong>{violation.code}</strong></div>
                          <p>{violation.message}</p>
                        </article>
                      ))}
                    </div>
                  )}
                </>
              ) : (
                <div className="risk-detail-empty">
                  <FileCheck2 size={27} />
                  <strong>Select a compliance decision</strong>
                  <span>Choose a record from the history to inspect the trade and evaluation outcome.</span>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      <div className="risk-module-footnote">
        <ShieldAlert size={15} />
        <span>
          Collection totals are database-wide. Search, risk distribution, approval counts and
          violation counts describe only the currently loaded page. Search does not scan other pages.
          This screen displays persisted API data; it does not calculate additional risk measures
          or create new compliance decisions.
        </span>
      </div>
    </section>
  )
}