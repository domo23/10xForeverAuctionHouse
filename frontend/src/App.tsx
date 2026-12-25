import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Clock3, LoaderCircle, Search, ShieldCheck } from 'lucide-react'

import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { fetchMarketItems, MarketRequestError, type MarketApiItem, type MarketItemsResponse } from '@/market/api'
import { formatCopper } from '@/market/price'

const pageSize = 50

type Listing = MarketApiItem & {
  category: string
  details: string
  itemName: string
}

function toListing(item: MarketApiItem): Listing {
  const metadata = item.metadata
  const details = [
    metadata?.itemLevel ? `Item level ${metadata.itemLevel}` : null,
    metadata?.requiredLevel ? `Requires level ${metadata.requiredLevel}` : null,
  ].filter(Boolean).join(' · ')

  return {
    ...item,
    category: metadata?.category?.label ?? 'Uncategorized',
    itemName: metadata?.name ?? `Item ${item.itemId}`,
    metadata: metadata ? { ...metadata, category: metadata.category } : null,
    details,
  }
}

function sortByBuyout(listings: Listing[]) {
  return [...new Map(listings.map((listing) => [listing.auctionId, listing])).values()]
    .sort((left, right) => {
      if (left.buyoutCopper === null) return right.buyoutCopper === null ? left.auctionId - right.auctionId : 1
      if (right.buyoutCopper === null) return -1
      return left.buyoutCopper - right.buyoutCopper || left.auctionId - right.auctionId
    })
}

function formatFreshness(response: MarketItemsResponse | null) {
  if (!response?.sourceLastModifiedAt) return 'Freshness unavailable'
  return `Updated ${new Date(response.sourceLastModifiedAt).toLocaleString()}`
}

function App() {
  const [query, setQuery] = useState('')
  const [submittedQuery, setSubmittedQuery] = useState('')
  const [response, setResponse] = useState<MarketItemsResponse | null>(null)
  const [listings, setListings] = useState<Listing[]>([])
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [initialError, setInitialError] = useState<MarketRequestError | null>(null)
  const [loadMoreError, setLoadMoreError] = useState<MarketRequestError | null>(null)
  const [retry, setRetry] = useState(0)
  const loadMoreSentinel = useRef<HTMLDivElement>(null)
  const loadingMoreRef = useRef(false)

  const loadInitialPage = useCallback(async (signal: AbortSignal) => {
    setLoading(true)
    setInitialError(null)
    setLoadMoreError(null)
    setResponse(null)
    setListings([])
    try {
      const nextResponse = await fetchMarketItems({ name: submittedQuery, page: 0, size: pageSize }, signal)
      setResponse(nextResponse)
      setListings(nextResponse.items.map(toListing))
    } catch (error) {
      if (error instanceof DOMException && error.name === 'AbortError') return
      setInitialError(error instanceof MarketRequestError ? error : new MarketRequestError({
        code: 'REQUEST_FAILED',
        message: 'The market could not be loaded.',
        retryable: true,
        requestId: null,
      }))
    } finally {
      if (!signal.aborted) setLoading(false)
    }
  }, [submittedQuery])

  useEffect(() => {
    const controller = new AbortController()
    void loadInitialPage(controller.signal)
    return () => controller.abort()
  }, [loadInitialPage, retry])

  const sortedListings = useMemo(() => sortByBuyout(listings), [listings])
  const hasNext = response?.hasNext ?? false

  const loadNextPage = useCallback(async () => {
    if (!response || !hasNext || loadingMoreRef.current || loading) return
    loadingMoreRef.current = true
    setLoadingMore(true)
    setLoadMoreError(null)
    try {
      const nextResponse = await fetchMarketItems({
        name: submittedQuery,
        page: response.page + 1,
        size: pageSize,
      })
      setResponse(nextResponse)
      setListings((current) => [...current, ...nextResponse.items.map(toListing)])
    } catch (error) {
      if (!(error instanceof DOMException && error.name === 'AbortError')) {
        setLoadMoreError(error instanceof MarketRequestError ? error : new MarketRequestError({
          code: 'REQUEST_FAILED',
          message: 'Could not load more listings.',
          retryable: true,
          requestId: null,
        }))
      }
    } finally {
      loadingMoreRef.current = false
      setLoadingMore(false)
    }
  }, [hasNext, loading, response, submittedQuery])

  useEffect(() => {
    const sentinel = loadMoreSentinel.current
    if (!sentinel || !hasNext || loadingMore || loading || loadMoreError) return
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) void loadNextPage()
    }, { rootMargin: '240px' })
    observer.observe(sentinel)
    return () => observer.disconnect()
  }, [hasNext, loadMoreError, loading, loadingMore, loadNextPage])

  const isEmpty = !loading && !initialError && sortedListings.length === 0
  const isStale = response?.freshnessStatus === 'STALE'

  return (
    <main className="min-h-screen bg-background">
      <header className="border-b bg-card/80">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-6 py-5">
          <div className="flex items-center gap-3">
            <div className="flex size-10 items-center justify-center rounded-lg bg-primary text-primary-foreground">
              <ShieldCheck className="size-5" aria-hidden="true" />
            </div>
            <div>
              <p className="text-lg font-semibold tracking-tight">Auction House</p>
              <p className="text-xs text-muted-foreground">A clearer view of the market</p>
            </div>
          </div>
          <Badge variant="outline" className="hidden sm:inline-flex">Live market</Badge>
        </div>
      </header>

      <div className="mx-auto max-w-7xl space-y-8 px-6 py-10">
        <section className="space-y-5">
          <div className="max-w-2xl space-y-2">
            <p className="text-sm font-medium text-primary">Browse the market</p>
            <h1 className="text-3xl font-semibold tracking-tight sm:text-4xl">Find your next great deal.</h1>
            <p className="text-muted-foreground">Search the latest usable market snapshot and compare buyouts at a glance.</p>
          </div>
          <form
            className="flex flex-col gap-3 rounded-xl border bg-card p-3 shadow-sm sm:flex-row"
            onSubmit={(event) => {
              event.preventDefault()
              setSubmittedQuery(query.trim())
            }}
          >
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" aria-hidden="true" />
              <Input
                aria-label="Search market items"
                placeholder="Search item names"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                disabled={loading}
                className="h-11 border-0 pl-10 shadow-none focus-visible:ring-0"
              />
            </div>
            <Button type="submit" size="lg" className="h-11 px-6" disabled={loading}>Search market</Button>
          </form>
        </section>

        {isStale && (
          <div role="status" className="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950">
            Showing the last usable market snapshot. The source may be out of date.
          </div>
        )}

        <section aria-labelledby="auction-listings-heading">
          <div className="mb-5 flex flex-col gap-2 border-b pb-4 sm:flex-row sm:items-end sm:justify-between">
            <div>
              <h2 id="auction-listings-heading" className="font-semibold">Auction listings</h2>
              <p className="text-sm text-muted-foreground">Ordered by lowest buyout</p>
            </div>
            <span className="flex items-center gap-1 text-xs text-muted-foreground">
              <Clock3 className="size-3.5" aria-hidden="true" />
              {formatFreshness(response)}
            </span>
          </div>

          {loading && (
            <Card className="flex min-h-56 flex-col items-center justify-center gap-3 p-8 text-center">
              <LoaderCircle className="size-7 animate-spin text-primary" aria-hidden="true" />
              <p className="font-medium">Loading market listings…</p>
              <p className="text-sm text-muted-foreground">Fetching the latest usable snapshot.</p>
            </Card>
          )}

          {initialError && !loading && (
            <Card className="p-8 text-center">
              <p className="font-medium">The market could not be loaded.</p>
              <p className="mt-1 text-sm text-muted-foreground">{initialError.message}</p>
              <Button type="button" className="mt-5" onClick={() => setRetry((current) => current + 1)}>Retry</Button>
            </Card>
          )}

          {isEmpty && (
            <Card className="p-8 text-center">
              <p className="font-medium">No listings match this search.</p>
              <p className="mt-1 text-sm text-muted-foreground">Try a different item name.</p>
            </Card>
          )}

          {!loading && !initialError && !isEmpty && (
            <Card className="overflow-hidden">
              <Table>
                <TableHeader>
                  <TableRow className="bg-muted/40 hover:bg-muted/40">
                    <TableHead className="w-[42%] pl-6">Item</TableHead>
                    <TableHead>Qty</TableHead>
                    <TableHead>Bid</TableHead>
                    <TableHead>Buyout</TableHead>
                    <TableHead className="pr-6">Time left</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {sortedListings.map((listing) => (
                    <TableRow key={listing.auctionId}>
                      <TableCell className="py-4 pl-6">
                        <div className="font-medium">{listing.itemName}</div>
                        <div className="text-xs text-muted-foreground">{listing.category}{listing.details ? ` · ${listing.details}` : ''}</div>
                      </TableCell>
                      <TableCell>{listing.quantity}</TableCell>
                      <TableCell className="font-medium">{listing.bidCopper === null ? '—' : formatCopper(listing.bidCopper)}</TableCell>
                      <TableCell className="font-medium">{listing.buyoutCopper === null ? 'No buyout' : formatCopper(listing.buyoutCopper)}</TableCell>
                      <TableCell className="pr-6 text-muted-foreground">{listing.timeLeft ?? '—'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
              <div className="flex flex-col gap-3 border-t bg-muted/20 px-6 py-4 text-sm">
                {loadMoreError ? (
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <p role="alert" className="text-destructive">{loadMoreError.message} Your current rows are still available.</p>
                    <Button type="button" variant="outline" size="sm" onClick={() => void loadNextPage()}>Try again</Button>
                  </div>
                ) : (
                  <span className="text-muted-foreground">
                    Showing {sortedListings.length} of {response?.totalElements ?? sortedListings.length} matching listings{hasNext ? ' · Scroll to load more' : ''}
                  </span>
                )}
                {loadingMore && <span className="flex items-center gap-2 text-muted-foreground"><LoaderCircle className="size-4 animate-spin" aria-hidden="true" /> Loading more listings…</span>}
              </div>
              <div ref={loadMoreSentinel} aria-hidden="true" className="h-px" />
            </Card>
          )}
        </section>
      </div>
    </main>
  )
}

export default App
