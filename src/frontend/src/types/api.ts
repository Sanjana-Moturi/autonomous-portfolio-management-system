export type UUID = string

export type ClientStatus = 'ACTIVE' | 'SUSPENDED' | 'CLOSED'
export type RiskTolerance = 'CONSERVATIVE' | 'MODERATE' | 'AGGRESSIVE'
export type InvestmentObjective =
  | 'CAPITAL_PRESERVATION'
  | 'INCOME'
  | 'GROWTH'
  | 'TOTAL_RETURN'

export type RestrictionType = 'ISSUER' | 'SECTOR' | 'INSTRUMENT'
export type SimulationStatus =
  | 'CREATED'
  | 'RUNNING'
  | 'PAUSED'
  | 'COMPLETED'
  | 'FAILED'

export type TradeSide = 'BUY' | 'SELL'

export interface InvestmentProfile {
  riskTolerance: RiskTolerance
  investmentObjective: InvestmentObjective
  investmentHorizonDays: number
  baseCurrency: string
  liquidityReserve: number
  maxDrawdownPct: number
  minimumCashPct: number
  maxSingleIssuerExposurePct: number
  maxSectorExposurePct: number
  maxDurationYears: number
}

export interface ClientRestriction {
  id: UUID
  type: RestrictionType
  value: string
  createdAt: string
}

export interface Client {
  id: UUID
  clientCode: string
  displayName: string
  status: ClientStatus
  createdAt: string
  updatedAt: string
  investmentProfile: InvestmentProfile
  restrictions: ClientRestriction[]
}

export interface CreateClientRequest {
  clientCode: string
  displayName: string
  riskTolerance: RiskTolerance
  investmentObjective: InvestmentObjective
  investmentHorizonDays: number
  baseCurrency: string
  liquidityReserve: number
  maxDrawdownPct: number
  minimumCashPct: number
  maxSingleIssuerExposurePct: number
  maxSectorExposurePct: number
  maxDurationYears: number
  restrictions?: Array<{
    type: RestrictionType
    value: string
  }>
}

export interface Instrument {
  id: UUID
  instrumentCode: string
  issuerCode: string
  issuerName: string
  sector: string
  creditRating: string
  currency: string
  faceValue: number
  couponRate: number
  couponFrequency: string
  issueDate: string
  maturityDate: string
  dayCountConvention: string
  active: boolean
  createdAt: string
  updatedAt: string
}

export interface MarketQuote {
  id: UUID
  instrumentId: UUID
  instrumentCode: string
  observedAt: string
  cleanPrice: number
  accruedInterest: number | null
  bidPrice: number | null
  askPrice: number | null
  yieldToMaturity: number | null
  source: string
  createdAt: string
}

export interface CreatePortfolioRequest {
  portfolioCode: string
  clientId: UUID
  name: string
  baseCurrency: string
  initialCashBalance: number
}

export interface Portfolio {
  id: UUID
  portfolioCode: string
  clientId: UUID
  name: string
  baseCurrency: string
  cashBalance: number
  status: string
}

export interface SimulationRun {
  id: UUID
  status: SimulationStatus
  startDate: string
  totalDays: number
  currentDay: number
  randomSeed: number
  createdAt: string
  startedAt: string | null
  completedAt: string | null
  failureCode: string | null
  failureMessage: string | null
}

export interface CreateSimulationRequest {
  startDate: string
  totalDays: number
  randomSeed: number
}

export interface TradeExecution {
  id: UUID
  orderId: UUID
  quoteId: UUID
  executionPrice: number
  accruedInterest: number
  settlementAmount: number
  cashMovement: number
  executedAt: string
}

export interface TradeOrder {
  id: UUID
  portfolioId: UUID
  clientId: UUID
  instrumentId: UUID
  side: TradeSide
  quantity: number
  limitPrice: number
  status: string
  complianceDecisionId: UUID | null
  rejectionCode: string | null
  rejectionMessage: string | null
  createdAt: string
  updatedAt: string
}

export interface TradeSubmission {
  order: TradeOrder
  execution: TradeExecution | null
}

export interface SubmitTradeRequest {
  portfolioId: UUID
  instrumentId: UUID
  side: TradeSide
  quantity: number
  limitPrice: number
}

export interface Page<T> {
  content: T[]
  totalElements: number
  totalPages: number
  numberOfElements: number
  size: number
  number: number
  first: boolean
  last: boolean
  empty: boolean
}

export type RiskLevel = 'LOW' | 'MODERATE' | 'HIGH' | 'CRITICAL'

export type RiskMetricType =
  | 'VOLATILITY'
  | 'MAXIMUM_DRAWDOWN'
  | 'VALUE_AT_RISK'
  | 'EXPECTED_SHORTFALL'
  | 'DURATION'
  | 'MODIFIED_DURATION'
  | 'DV01'
  | 'CREDIT_RISK'
  | 'ISSUER_CONCENTRATION'
  | 'SECTOR_CONCENTRATION'
  | 'LIQUIDITY_RISK'

export type ComplianceStatus = 'APPROVED' | 'REJECTED'

export interface RiskMetric {
  type: RiskMetricType
  value: number
  riskLevel: RiskLevel
  measuredAt: string
  description: string
}

export interface RiskAssessment {
  id: UUID
  portfolioId: UUID
  clientId: UUID
  assessedAt: string
  overallRiskLevel: RiskLevel
  metrics: RiskMetric[]
}

export interface ComplianceViolation {
  code: string
  message: string
}

export interface ComplianceDecision {
  id: UUID
  portfolioId: UUID
  status: ComplianceStatus
  evaluatedAt: string
  clientId: UUID
  instrumentId: UUID
  tradeSide: TradeSide
  quantity: number
  proposedPrice: number
  violations: ComplianceViolation[]
}
