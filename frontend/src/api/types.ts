/** The API shapes the pages read. They mirror the backend's controllers. */
export interface AgentRow {
  id: number
  name: string
  baseUrl: string
  environment: string
  reachable: boolean
  interceptorCount?: number | null
  totalIntercepts?: number | null
  ai?: AiState | null
  lastSeen?: string | null
}

export interface AiState {
  available?: boolean
  model?: string
  pipeline?: boolean
  contributedEngines?: number
  recentDecisions?: number
}

export interface AgentDetail extends AgentRow {
  createdAt: string
  updatedAt: string
  status?: Record<string, unknown>
  error?: string | null
  fetchedAt?: string | null
}

export interface Snapshot {
  id: number
  agentId: number
  statusJson: string
  reachable: boolean
  error?: string | null
  fetchedAt: string
}

export interface FleetSummary {
  agents: number
  reachable: number
  unreachable: number
  intercepts: number
  aiAvailable: number
  decisions: number
  actionableDecisions: number
  generatedAt: string
  rows: AgentRow[]
}

export interface HookRule {
  id: number
  agentId: number
  name: string
  pointcut?: string | null
  adviceMode: string
  note?: string | null
  appliedBy: string
  appliedAt: string
  revokedAt?: string | null
}

export interface AiDecision {
  id: number
  agentId: number
  decidedAt: string
  requester?: string | null
  pipeline?: string | null
  subjectId?: string | null
  category?: string | null
  verdict?: string | null
  confidence?: number | null
  actionable: boolean
  engine?: string | null
  rationale?: string | null
}
