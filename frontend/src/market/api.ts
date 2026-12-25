export type FreshnessStatus = 'FRESH' | 'STALE' | 'UNKNOWN'

export type MarketApiItem = {
  auctionId: number
  itemId: number
  quantity: number
  buyoutCopper: number | null
  bidCopper: number | null
  timeLeft: string | null
  metadata: {
    name: string
    itemLevel: number | null
    requiredLevel: number | null
    category: { label: string | null } | null
  } | null
}

export type MarketItemsResponse = {
  region: string
  rulesetId: number
  rulesetName: string
  houseId: number
  houseName: string
  source: string
  fetchedAt: string
  sourceLastModifiedAt: string | null
  freshnessSeconds: number | null
  freshnessStatus: FreshnessStatus
  page: number
  size: number
  totalElements: number
  totalPages: number
  hasNext: boolean
  categories: string[]
  items: MarketApiItem[]
}

export type MarketQuery = {
  page?: number
  size?: number
  name?: string
  category?: string
}

export type MarketApiError = {
  code: string
  message: string
  retryable: boolean
  requestId: string | null
}

export class MarketRequestError extends Error {
  readonly retryable: boolean
  readonly requestId: string | null

  constructor(error: MarketApiError) {
    super(error.message)
    this.name = 'MarketRequestError'
    this.retryable = error.retryable
    this.requestId = error.requestId
  }
}

const apiBaseUrl = import.meta.env.VITE_MARKET_API_URL ?? ''
const defaultRegion = import.meta.env.VITE_MARKET_REGION ?? 'eu'
const defaultRulesetId = parsePositiveInteger(import.meta.env.VITE_MARKET_RULESET_ID, 2)
const defaultHouseId = parsePositiveInteger(import.meta.env.VITE_MARKET_HOUSE_ID, 111)

function parsePositiveInteger(value: string | undefined, fallback: number) {
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : fallback
}

export async function fetchMarketItems(query: MarketQuery = {}, signal?: AbortSignal) {
  const params = new URLSearchParams({
    region: defaultRegion,
    rulesetId: String(defaultRulesetId),
    houseId: String(defaultHouseId),
    page: String(query.page ?? 0),
    size: String(query.size ?? 50),
  })

  if (query.name?.trim()) params.set('name', query.name.trim())
  if (query.category?.trim()) params.set('category', query.category.trim())

  const response = await fetch(`${apiBaseUrl}/api/market/items?${params}`, { signal })
  if (!response.ok) {
    const error = await parseApiError(response)
    throw new MarketRequestError(error)
  }

  return parseMarketItemsResponse(await response.json())
}

async function parseApiError(response: Response): Promise<MarketApiError> {
  try {
    const payload: unknown = await response.json()
    if (isMarketApiError(payload)) return payload
  } catch {
    // The status text below is more useful than hiding a malformed error response.
  }

  return {
    code: `HTTP_${response.status}`,
    message: `The market service returned ${response.status}.`,
    retryable: response.status >= 500,
    requestId: null,
  }
}

function isMarketApiError(value: unknown): value is MarketApiError {
  if (!value || typeof value !== 'object') return false
  const payload = value as Record<string, unknown>
  return typeof payload.code === 'string' && typeof payload.message === 'string'
    && typeof payload.retryable === 'boolean'
    && (payload.requestId === null || typeof payload.requestId === 'string')
}

function parseMarketItemsResponse(value: unknown): MarketItemsResponse {
  if (!isRecord(value)
    || typeof value.region !== 'string'
    || typeof value.rulesetId !== 'number'
    || typeof value.rulesetName !== 'string'
    || typeof value.houseId !== 'number'
    || typeof value.houseName !== 'string'
    || typeof value.source !== 'string'
    || typeof value.fetchedAt !== 'string'
    || !isNullableString(value.sourceLastModifiedAt)
    || !isNullableNumber(value.freshnessSeconds)
    || !isFreshnessStatus(value.freshnessStatus)
    || typeof value.page !== 'number'
    || typeof value.size !== 'number'
    || typeof value.totalElements !== 'number'
    || typeof value.totalPages !== 'number'
    || typeof value.hasNext !== 'boolean'
    || !Array.isArray(value.categories)
    || !value.categories.every((category) => typeof category === 'string')
    || !Array.isArray(value.items)
    || !value.items.every(isMarketApiItem)) {
    throw new Error('The market service returned an invalid response.')
  }

  function isFreshnessStatus(value: unknown): value is FreshnessStatus {
    return value === 'FRESH' || value === 'STALE' || value === 'UNKNOWN'
  }

  return value as unknown as MarketItemsResponse
}

function isMarketApiItem(value: unknown): value is MarketApiItem {
  if (!isRecord(value)
    || typeof value.auctionId !== 'number'
    || typeof value.itemId !== 'number'
    || typeof value.quantity !== 'number'
    || !isNullableNumber(value.buyoutCopper)
    || !isNullableNumber(value.bidCopper)
    || !isNullableString(value.timeLeft)) {
    return false
  }
  return value.metadata === null || isMarketMetadata(value.metadata)
}

function isNullableNumber(value: unknown): value is number | null {
  return value === null || typeof value === 'number'
}

function isNullableString(value: unknown): value is string | null {
  return value === null || typeof value === 'string'
}

function isMarketMetadata(value: unknown): value is NonNullable<MarketApiItem['metadata']> {
  if (!isRecord(value)
    || typeof value.name !== 'string'
    || !isNullableNumber(value.itemLevel)
    || !isNullableNumber(value.requiredLevel)) {
    return false
  }
  return value.category === null || (
    isRecord(value.category)
    && isNullableString(value.category.label)
  )
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}
