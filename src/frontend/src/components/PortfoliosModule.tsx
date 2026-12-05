
import { useState, type FormEvent } from 'react'
import {
  AlertCircle,
  ArrowDownToLine,
  BriefcaseBusiness,
  CheckCircle2,
  Search,
  Wallet,
} from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client'
import type { Client, CreatePortfolioRequest, Portfolio } from '../types/api'

function formatMoney(value: number, currency: string): string {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2,
  }).format(value)
}

function PortfolioCard({ portfolio }: { portfolio: Portfolio }) {
  return (
    <article className="portfolio-card">
      <div className="portfolio-card-heading">
        <div className="portfolio-icon"><BriefcaseBusiness size={19} /></div>
        <span className={`status-pill ${
          portfolio.status === 'ACTIVE' ? 'status-active' : 'status-inactive'
        }`}>
          <i />
          {portfolio.status}
        </span>
      </div>

      <p className="module-overline">{portfolio.portfolioCode}</p>
      <h3>{portfolio.name}</h3>

      <div className="portfolio-balance">
        <span>Available cash balance</span>
        <strong>{formatMoney(portfolio.cashBalance, portfolio.baseCurrency)}</strong>
      </div>

      <div className="portfolio-card-footer">
        <span>Portfolio UUID</span>
        <strong>{portfolio.id}</strong>
      </div>
      <div className="portfolio-card-footer">
        <span>Client UUID</span>
        <strong>{portfolio.clientId}</strong>
      </div>
    </article>
  )
}

export default function PortfoliosModule() {
  const [portfolioCode, setPortfolioCode] = useState('')
  const [clientId, setClientId] = useState('')
  const [name, setName] = useState('')
  const [baseCurrency, setBaseCurrency] = useState('INR')
  const [initialCashBalance, setInitialCashBalance] = useState('100000')
  const [verifiedClient, setVerifiedClient] = useState<Client | null>(null)
  const [verifyingClient, setVerifyingClient] = useState(false)
  const [creating, setCreating] = useState(false)
  const [lookingUp, setLookingUp] = useState(false)
  const [lookupId, setLookupId] = useState('')
  const [portfolios, setPortfolios] = useState<Portfolio[]>([])
  const [lookupClientId, setLookupClientId] = useState('')
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  async function verifyClient(): Promise<void> {
    setError('')
    setSuccess('')
    setVerifiedClient(null)

    if (!clientId.trim()) {
      setError('Enter a client UUID first.')
      return
    }

    setVerifyingClient(true)
    try {
      const client = await api.getClient(clientId.trim())
      setVerifiedClient(client)

      if (client.status !== 'ACTIVE') {
        setError(`This client is ${client.status}. Only active clients should receive new portfolios.`)
      } else {
        setSuccess(`Verified client: ${client.displayName} (${client.clientCode}).`)
      }
    } catch (requestError) {
      setError(getApiErrorMessage(requestError))
    } finally {
      setVerifyingClient(false)
    }
  }

  async function createPortfolio(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSuccess('')

    if (!verifiedClient || verifiedClient.id !== clientId.trim()) {
      setError('Verify the client UUID before creating a portfolio.')
      return
    }

    if (verifiedClient.status !== 'ACTIVE') {
      setError('A new portfolio cannot be created for a non-active client.')
      return
    }

    const amount = Number(initialCashBalance)
    if (!Number.isFinite(amount) || amount < 0) {
      setError('Initial cash balance must be a valid non-negative number.')
      return
    }

    const request: CreatePortfolioRequest = {
      portfolioCode: portfolioCode.trim(),
      clientId: verifiedClient.id,
      name: name.trim(),
      baseCurrency: baseCurrency.trim(),
      initialCashBalance: amount,
    }

    setCreating(true)
    try {
      const created = await api.createPortfolio(request)
      setPortfolios((current) => [
        created,
        ...current.filter((portfolio) => portfolio.id !== created.id),
      ])
      setSuccess(`Portfolio ${created.portfolioCode} was created successfully.`)
      setLookupId(created.id)
      setPortfolioCode('')
      setName('')
      setInitialCashBalance('100000')
    } catch (requestError) {
      setError(getApiErrorMessage(requestError))
    } finally {
      setCreating(false)
    }
  }

  async function findPortfolio(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSuccess('')
    setLookingUp(true)

    try {
      const portfolio = await api.getPortfolio(lookupId.trim())
      setPortfolios((current) => [
        portfolio,
        ...current.filter((item) => item.id !== portfolio.id),
      ])
      setSuccess('Portfolio retrieved successfully.')
    } catch (requestError) {
      setError(getApiErrorMessage(requestError))
    } finally {
      setLookingUp(false)
    }
  }

  async function findClientPortfolios(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSuccess('')
    setLookingUp(true)

    try {
      const result = await api.getClientPortfolios(lookupClientId.trim())
      setPortfolios(result)
      setSuccess(`${result.length} portfolio(s) retrieved for this client.`)
    } catch (requestError) {
      setError(getApiErrorMessage(requestError))
    } finally {
      setLookingUp(false)
    }
  }

  return (
    <div className="module-page">
      <div className="module-heading">
        <div>
          <p className="module-overline">PORTFOLIO OPERATIONS</p>
          <h1>Portfolios</h1>
          <p>Create portfolios, retrieve records and inspect cash balances.</p>
        </div>
        <div className="module-heading-icon"><Wallet size={23} /></div>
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

      <section className="module-panel">
        <div className="client-subheading">
          <BriefcaseBusiness size={18} />
          <div>
            <h3>Create a portfolio</h3>
            <p>Associate a new portfolio with an existing active client.</p>
          </div>
        </div>

        <div className="portfolio-client-verification">
          <div className="form-field">
            <label htmlFor="portfolio-client-id">Client UUID</label>
            <input
              id="portfolio-client-id"
              value={clientId}
              onChange={(event) => {
                setClientId(event.target.value)
                setVerifiedClient(null)
                setSuccess('')
                setError('')
              }}
              placeholder="Enter an existing client UUID"
              required
            />
          </div>
          <button
            type="button"
            className="secondary-button"
            onClick={verifyClient}
            disabled={verifyingClient || !clientId.trim()}
          >
            {verifyingClient ? 'Verifying...' : 'Verify client'}
          </button>
        </div>

        {verifiedClient && (
          <div className="verified-client">
            <CheckCircle2 size={17} />
            <div>
              <strong>{verifiedClient.displayName}</strong>
              <span>{verifiedClient.clientCode} · {verifiedClient.status}</span>
            </div>
          </div>
        )}

        <form className="module-form" onSubmit={createPortfolio}>
          <div className="form-grid">
            <div className="form-field">
              <label htmlFor="portfolio-code">Portfolio code</label>
              <input
                id="portfolio-code"
                value={portfolioCode}
                onChange={(event) => setPortfolioCode(event.target.value)}
                maxLength={40}
                placeholder="e.g. PORT-CLIENT-001"
                required
              />
            </div>

            <div className="form-field">
              <label htmlFor="portfolio-name">Portfolio name</label>
              <input
                id="portfolio-name"
                value={name}
                onChange={(event) => setName(event.target.value)}
                maxLength={120}
                placeholder="e.g. Long-term investment portfolio"
                required
              />
            </div>

            <div className="form-field">
              <label htmlFor="portfolio-currency">Base currency</label>
              <input
                id="portfolio-currency"
                value={baseCurrency}
                onChange={(event) => setBaseCurrency(event.target.value.toUpperCase())}
                maxLength={3}
                minLength={3}
                pattern="[A-Z]{3}"
                required
              />
            </div>

            <div className="form-field">
              <label htmlFor="portfolio-cash">Initial cash balance</label>
              <input
                id="portfolio-cash"
                type="number"
                min="0"
                step="0.01"
                value={initialCashBalance}
                onChange={(event) => setInitialCashBalance(event.target.value)}
                required
              />
            </div>
          </div>

          <button
            className="primary-button"
            type="submit"
            disabled={creating || !verifiedClient || verifiedClient.status !== 'ACTIVE'}
          >
            <ArrowDownToLine size={17} />
            {creating ? 'Creating portfolio...' : 'Create portfolio'}
          </button>
        </form>
      </section>

      <section className="module-panel">
        <div className="client-subheading">
          <Search size={18} />
          <div>
            <h3>Find a portfolio</h3>
            <p>Retrieve a portfolio using its UUID.</p>
          </div>
        </div>
        <form className="portfolio-lookup-form" onSubmit={findPortfolio}>
          <div className="form-field">
            <label htmlFor="portfolio-lookup-id">Portfolio UUID</label>
            <input
              id="portfolio-lookup-id"
              value={lookupId}
              onChange={(event) => setLookupId(event.target.value)}
              placeholder="Enter portfolio UUID"
              required
            />
          </div>
          <button className="secondary-button" type="submit" disabled={lookingUp}>
            {lookingUp ? 'Searching...' : 'Find portfolio'}
          </button>
        </form>
      </section>

      <section className="module-panel">
        <div className="client-subheading">
          <Search size={18} />
          <div>
            <h3>Find portfolios by client</h3>
            <p>Retrieve all portfolios associated with one client UUID.</p>
          </div>
        </div>
        <form className="portfolio-lookup-form" onSubmit={findClientPortfolios}>
          <div className="form-field">
            <label htmlFor="portfolio-lookup-client-id">Client UUID</label>
            <input
              id="portfolio-lookup-client-id"
              value={lookupClientId}
              onChange={(event) => setLookupClientId(event.target.value)}
              placeholder="Enter client UUID"
              required
            />
          </div>
          <button className="secondary-button" type="submit" disabled={lookingUp}>
            {lookingUp ? 'Searching...' : 'Find client portfolios'}
          </button>
        </form>
      </section>

      <section className="portfolio-results">
        <div className="client-subheading">
          <Wallet size={18} />
          <div>
            <h3>Portfolio records</h3>
            <p>{portfolios.length} record(s) currently displayed from backend responses.</p>
          </div>
        </div>

        {portfolios.length === 0 ? (
          <div className="client-no-restrictions">
            No portfolio records loaded. Create a portfolio or use one of the lookup tools above.
          </div>
        ) : (
          <div className="portfolio-grid">
            {portfolios.map((portfolio) => (
              <PortfolioCard key={portfolio.id} portfolio={portfolio} />
            ))}
          </div>
        )}
      </section>
    </div>
  )
}
