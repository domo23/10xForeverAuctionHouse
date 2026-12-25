import { useEffect, useMemo, useRef, useState } from 'react'
import { Clock3, LoaderCircle, Search, ShieldCheck } from 'lucide-react'

import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'

import { formatCopper } from './price'
import { marketListings, marketSnapshotLastUpdated, type MarketListing } from './fixtures'

export type MarketDashboardState = 'default' | 'populated' | 'loading' | 'empty' | 'stale' | 'initial-error' | 'load-more-error'

type MarketDashboardProps = {
  state?: MarketDashboardState
  listings?: MarketListing[]
  snapshotLastUpdated?: string
}

const pageSize = 4

function sortByBuyout(listings: MarketListing[]) {
  return [...new Map(listings.map((listing) => [listing.id, listing])).values()]
    .sort((left, right) => left.buyoutCopper - right.buyoutCopper || left.id - right.id)
}

function MarketDashboard({
  state = 'default',
  listings = marketListings,
  snapshotLastUpdated = marketSnapshotLastUpdated,
}: MarketDashboardProps) {
  const [query, setQuery] = useState('')
  const [submittedQuery, setSubmittedQuery] = useState('')
  const [page, setPage] = useState(1)
  const loadMoreSentinel = useRef<HTMLDivElement>(null)

  const filteredListings = useMemo(() => {
    const normalizedQuery = submittedQuery.trim().toLocaleLowerCase()
    return sortByBuyout(
      listings.filter((listing) => {
        const matchesQuery = listing.itemName.toLocaleLowerCase().includes(normalizedQuery)
        return matchesQuery
      }),
    )
  }, [listings, submittedQuery])

  const visibleListings = filteredListings.slice(0, page * pageSize)
  const hasMore = visibleListings.length < filteredListings.length
  const isInitialError = state === 'initial-error'
  const isLoading = state === 'loading'
  const isEmpty = state === 'empty' || (!isLoading && !isInitialError && visibleListings.length === 0)
  const showStale = state === 'stale'
  const showLoadMoreError = state === 'load-more-error'

  useEffect(() => {
    const sentinel = loadMoreSentinel.current
    if (!sentinel || !hasMore || showLoadMoreError || isLoading || isInitialError) return

    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) setPage((currentPage) => currentPage + 1)
    }, { rootMargin: '160px' })

    observer.observe(sentinel)
    return () => observer.disconnect()
  }, [hasMore, isInitialError, isLoading, showLoadMoreError])

  function submitSearch() {
    setSubmittedQuery(query)
    setPage(1)
  }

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
          <Badge variant="outline" className="hidden sm:inline-flex">Storybook market mockup</Badge>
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
            className="flex flex-col gap-3 rounded-xl border bg-card p-3 shadow-sm md:flex-row"
            onSubmit={(event) => {
              event.preventDefault()
              submitSearch()
            }}
          >
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" aria-hidden="true" />
              <Input
                aria-label="Search market items"
                placeholder="Search item names"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                className="h-11 border-0 pl-10 shadow-none focus-visible:ring-0"
              />
            </div>
            <Button type="submit" size="lg" className="h-11 px-6">Search market</Button>
          </form>
        </section>

        {showStale && (
          <div className="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950">
            Showing the last usable snapshot from 1 hour ago. The latest refresh failed, so these rows may be out of date.
          </div>
        )}

        <section aria-labelledby="auction-listings-heading">
          <div className="mb-5 flex items-end justify-between border-b pb-4">
            <div><h2 id="auction-listings-heading" className="font-semibold">Auction listings</h2><p className="text-sm text-muted-foreground">Bid and buyout values use WoW denominations</p></div>
            <span className="flex items-center gap-1 text-xs text-muted-foreground"><Clock3 className="size-3.5" aria-hidden="true" /> Updated {snapshotLastUpdated}</span>
          </div>

          {isLoading && (
            <Card className="flex min-h-56 flex-col items-center justify-center gap-3 p-8 text-center">
              <LoaderCircle className="size-7 animate-spin text-primary" aria-hidden="true" />
              <p className="font-medium">Loading market listings…</p>
              <p className="text-sm text-muted-foreground">Fetching the latest usable snapshot.</p>
            </Card>
          )}

          {isInitialError && (
            <Card className="p-8 text-center">
              <p className="font-medium">The market could not be loaded.</p>
              <p className="mt-1 text-sm text-muted-foreground">Try again when the market service is available.</p>
              <Button type="button" className="mt-5" onClick={() => window.location.reload()}>Retry</Button>
            </Card>
          )}

          {!isLoading && !isInitialError && isEmpty && (
            <Card className="p-8 text-center">
              <p className="font-medium">No listings match this search.</p>
              <p className="mt-1 text-sm text-muted-foreground">Try a different item name.</p>
            </Card>
          )}

          {!isLoading && !isInitialError && !isEmpty && (
            <Card className="overflow-hidden">
              <Table>
                <TableHeader><TableRow className="bg-muted/40 hover:bg-muted/40"><TableHead className="w-[32%] pl-6">Item</TableHead><TableHead>Seller</TableHead><TableHead>Qty</TableHead><TableHead>Bid</TableHead><TableHead className="pr-6">Buyout</TableHead></TableRow></TableHeader>
                <TableBody>
                  {visibleListings.map((listing) => <TableRow key={listing.id}><TableCell className="py-4 pl-6"><div className="font-medium">{listing.itemName}</div><div className="text-xs text-muted-foreground">{listing.category} · {listing.details}</div></TableCell><TableCell className="text-muted-foreground">{listing.seller}</TableCell><TableCell>{listing.quantity}</TableCell><TableCell className="font-medium">{formatCopper(listing.bidCopper)}</TableCell><TableCell className="pr-6 font-medium">{formatCopper(listing.buyoutCopper)}</TableCell></TableRow>)}
                </TableBody>
              </Table>
              <div className="flex flex-col gap-3 border-t bg-muted/20 px-6 py-4 text-sm sm:flex-row sm:items-center sm:justify-between">
                {showLoadMoreError && <p className="text-destructive">Could not load more listings. Your current rows are still available.</p>}
                {!showLoadMoreError && <span className="text-muted-foreground">Showing {visibleListings.length} of {filteredListings.length} matching listings{hasMore ? ' · Scroll to load more' : ''}</span>}
              </div>
              <div ref={loadMoreSentinel} aria-hidden="true" className="h-px" />
            </Card>
          )}
        </section>
      </div>
    </main>
  )
}

export { MarketDashboard }
