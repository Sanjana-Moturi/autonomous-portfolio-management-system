import axios, { type AxiosError } from 'axios'

const http = axios.create({
  baseURL: '/',
  timeout: 20000,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
})

let authorizationHeader: string | null = null

export function setCredentials(username: string, password: string): void {
  const encoded = btoa(`${username}:${password}`)
  authorizationHeader = `Basic ${encoded}`
}

export function clearCredentials(): void {
  authorizationHeader = null
}

http.interceptors.request.use((config) => {
  if (authorizationHeader) {
    config.headers.Authorization = authorizationHeader
  }

  return config
})

export function getApiErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const axiosError = error as AxiosError<{
      message?: string
      detail?: string
      error?: string
    }>

    if (axiosError.response?.status === 401) {
      return 'Authentication failed. Check your backend username and password.'
    }

    if (axiosError.response?.status === 403) {
      return 'Your account is not authorized to perform this operation.'
    }

    if (axiosError.response?.data?.detail) {
      return axiosError.response.data.detail
    }

    if (axiosError.response?.data?.message) {
      return axiosError.response.data.message
    }

    if (axiosError.response?.data?.error) {
      return axiosError.response.data.error
    }

    if (axiosError.code === 'ECONNABORTED') {
      return 'The backend request timed out.'
    }

    if (!axiosError.response) {
      return 'Cannot reach the backend. Check that Spring Boot is running on port 8080.'
    }

    return `Backend request failed with status ${axiosError.response.status}.`
  }

  return error instanceof Error ? error.message : 'An unexpected error occurred.'
}

export const api = {
  async verifyCredentials(): Promise<void> {
    await http.get('/api/v1/instruments')
  },

  async getInstruments() {
    return (await http.get<import('../types/api').Instrument[]>(
      '/api/v1/instruments',
    )).data
  },

  async getInstrument(instrumentCode: string) {
    return (await http.get<import('../types/api').Instrument>(
      `/api/v1/instruments/${encodeURIComponent(instrumentCode)}`,
    )).data
  },

  async getClient(clientId: string) {
    return (await http.get<import('../types/api').Client>(
      `/api/v1/clients/${clientId}`,
    )).data
  },

  async createClient(request: import('../types/api').CreateClientRequest) {
    return (await http.post<import('../types/api').Client>(
      '/api/v1/clients',
      request,
    )).data
  },

    async updateClientDisplayName(clientId: string, displayName: string) {
    return (await http.patch<import('../types/api').Client>(
      `/api/v1/clients/${clientId}/display-name`,
      { displayName },
    )).data
  },

  async changeClientStatus(
    clientId: string,
    status: import('../types/api').ClientStatus,
  ) {
    return (await http.patch<import('../types/api').Client>(
      `/api/v1/clients/${clientId}/status`,
      { status },
    )).data
  },

  async getPortfolio(portfolioId: string) {
    return (await http.get<import('../types/api').Portfolio>(
      `/api/v1/portfolios/${portfolioId}`,
    )).data
  },

  async getClientPortfolios(clientId: string) {
    return (await http.get<import('../types/api').Portfolio[]>(
      `/api/v1/portfolios/client/${clientId}`,
    )).data
  },

  async createPortfolio(request: import('../types/api').CreatePortfolioRequest) {
    return (await http.post<import('../types/api').Portfolio>(
      '/api/v1/portfolios',
      request,
    )).data
  },

  async getLatestQuote(instrumentCode: string) {
    return (await http.get<import('../types/api').MarketQuote>(
      `/api/v1/market/quotes/${encodeURIComponent(instrumentCode)}/latest`,
    )).data
  },

  async getQuoteHistory(instrumentCode: string) {
    return (await http.get<import('../types/api').MarketQuote[]>(
      `/api/v1/market/quotes/${encodeURIComponent(instrumentCode)}/history`,
    )).data
  },

  async getSimulations(page = 0, size = 20) {
    return (await http.get<import('../types/api').Page<import('../types/api').SimulationRun>>(
      '/api/v1/simulations',
      { params: { page, size, sort: 'createdAt,desc' } },
    )).data
  },

  async getSimulation(simulationRunId: string) {
    return (await http.get<import('../types/api').SimulationRun>(
      `/api/v1/simulations/${simulationRunId}`,
    )).data
  },

  async createSimulation(request: import('../types/api').CreateSimulationRequest) {
    return (await http.post<import('../types/api').SimulationRun>(
      '/api/v1/simulations',
      request,
      { timeout: 0 },
    )).data
  },

  async getRiskAssessments(page = 0, size = 25) {
    return (await http.get<import('../types/api').Page<import('../types/api').RiskAssessment>>(
      '/api/v1/risk/assessments',
      { params: { page, size } },
    )).data
  },

  async getRiskAssessment(assessmentId: string) {
    return (await http.get<import('../types/api').RiskAssessment>(
      `/api/v1/risk/assessments/${assessmentId}`,
    )).data
  },

  async getRiskAssessmentsByPortfolio(portfolioId: string) {
    return (await http.get<import('../types/api').RiskAssessment[]>(
      `/api/v1/risk/assessments/portfolio/${portfolioId}`,
    )).data
  },

  async getRiskAssessmentsByClient(clientId: string) {
    return (await http.get<import('../types/api').RiskAssessment[]>(
      `/api/v1/risk/assessments/client/${clientId}`,
    )).data
  },

  async getComplianceDecisions(page = 0, size = 25) {
    return (await http.get<import('../types/api').Page<import('../types/api').ComplianceDecision>>(
      '/api/v1/compliance/decisions',
      { params: { page, size } },
    )).data
  },

  async getComplianceDecision(decisionId: string) {
    return (await http.get<import('../types/api').ComplianceDecision>(
      `/api/v1/compliance/decisions/${decisionId}`,
    )).data
  },

  async getComplianceDecisionsByPortfolio(portfolioId: string) {
    return (await http.get<import('../types/api').ComplianceDecision[]>(
      `/api/v1/compliance/decisions/portfolio/${portfolioId}`,
    )).data
  },

  async getComplianceDecisionsByClient(clientId: string) {
    return (await http.get<import('../types/api').ComplianceDecision[]>(
      `/api/v1/compliance/decisions/client/${clientId}`,
    )).data
  },

  async getComplianceDecisionsByInstrument(instrumentId: string) {
    return (await http.get<import('../types/api').ComplianceDecision[]>(
      `/api/v1/compliance/decisions/instrument/${instrumentId}`,
    )).data
  },
  async submitTrade(
    request: import('../types/api').SubmitTradeRequest,
    idempotencyKey: string,
  ) {
    return (await http.post<import('../types/api').TradeSubmission>(
      '/api/v1/trades',
      request,
      { headers: { 'Idempotency-Key': idempotencyKey } },
    )).data
  },
}
