import { ArrowUpRight, ChevronDown, Clock3, Search, ShieldCheck } from 'lucide-react'

import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'

type Auction = {
  item: string
  details: string
  seller: string
  quantity: number
  price: string
  buyout: string
  status: 'Good value' | 'Popular' | 'New listing'
  updated: string
}

const auctions: Auction[] = [
  {
    item: 'Moonberry Juice',
    details: 'Consumable · 20 charges',
    seller: 'Ironforge Market',
    quantity: 42,
    price: '12g 40s',
    buyout: '14g 00s',
    status: 'Good value',
    updated: '2 min ago',
  },
  {
    item: 'Glowing Brightwood Staff',
    details: 'Weapon · Item level 42',
    seller: 'Silverpine Traders',
    quantity: 1,
    price: '184g 00s',
    buyout: '220g 00s',
    status: 'Popular',
    updated: '4 min ago',
  },
  {
    item: 'Runecloth',
    details: 'Trade good · 20 pieces',
    seller: 'The Copper Kettle',
    quantity: 85,
    price: '8g 75s',
    buyout: '10g 00s',
    status: 'New listing',
    updated: '6 min ago',
  },
  {
    item: 'Greater Arcane Elixir',
    details: 'Consumable · 5 minutes',
    seller: 'Alchemist Row',
    quantity: 16,
    price: '31g 50s',
    buyout: '36g 00s',
    status: 'Good value',
    updated: '8 min ago',
  },
  {
    item: 'Black Dragonscale',
    details: 'Trade good · 12 pieces',
    seller: 'Dustwallow Exchange',
    quantity: 12,
    price: '76g 00s',
    buyout: '90g 00s',
    status: 'New listing',
    updated: '11 min ago',
  },
  {
    item: 'Gloves of the Dawn',
    details: 'Armor · Plate · Item level 38',
    seller: 'Northwatch Goods',
    quantity: 1,
    price: '96g 25s',
    buyout: '125g 00s',
    status: 'Popular',
    updated: '14 min ago',
  },
]

const statusVariant = {
  'Good value': 'default',
  Popular: 'secondary',
  'New listing': 'outline',
} as const

function App() {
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
          <Badge variant="outline" className="hidden sm:inline-flex">
            Illustrative market snapshot
          </Badge>
        </div>
      </header>

      <div className="mx-auto max-w-7xl space-y-8 px-6 py-10">
        <section className="space-y-5">
          <div className="max-w-2xl space-y-2">
            <p className="text-sm font-medium text-primary">Browse the market</p>
            <h1 className="text-3xl font-semibold tracking-tight sm:text-4xl">
              Find your next great deal.
            </h1>
            <p className="text-muted-foreground">
              Search a representative selection of auctions and compare prices at a glance.
            </p>
          </div>

          <div className="flex flex-col gap-3 rounded-xl border bg-card p-3 shadow-sm md:flex-row">
            <div className="relative flex-1">
              <Search
                className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground"
                aria-hidden="true"
              />
              <Input
                aria-label="Search auctions"
                placeholder="Search items, materials, or equipment"
                className="h-11 border-0 pl-10 shadow-none focus-visible:ring-0"
              />
            </div>
            <div className="relative min-w-52">
              <Select aria-label="Choose a category" defaultValue="all" className="h-11 pr-9">
                <option value="all">All categories</option>
                <option value="consumables">Consumables</option>
                <option value="equipment">Equipment</option>
                <option value="trade-goods">Trade goods</option>
              </Select>
              <ChevronDown
                className="pointer-events-none absolute right-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground"
                aria-hidden="true"
              />
            </div>
            <Button type="button" size="lg" className="h-11 px-6">
              Search market
            </Button>
          </div>
        </section>

        <section aria-labelledby="market-summary-heading" className="space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 id="market-summary-heading" className="font-semibold">
                Market at a glance
              </h2>
              <p className="text-sm text-muted-foreground">Sample metrics for this dashboard preview</p>
            </div>
            <span className="hidden items-center gap-1 text-xs text-muted-foreground sm:flex">
              <Clock3 className="size-3.5" aria-hidden="true" />
              Example data
            </span>
          </div>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {[
              ['12,480', 'Sample listings', '+8.2% vs. prior sample'],
              ['86g 40s', 'Sample median price', 'Across tracked items'],
              ['324', 'Sample new today', 'Illustrative activity'],
              ['72%', 'Sample sell-through', 'Based on sample rows'],
            ].map(([value, label, detail]) => (
              <Card key={label}>
                <CardHeader className="pb-3">
                  <CardDescription>{label}</CardDescription>
                  <CardTitle className="text-2xl">{value}</CardTitle>
                </CardHeader>
                <CardContent className="text-xs text-muted-foreground">{detail}</CardContent>
              </Card>
            ))}
          </div>
        </section>

        <section aria-labelledby="auction-listings-heading">
          <Tabs defaultValue="all">
            <div className="mb-5 flex flex-col gap-4 border-b pb-4 sm:flex-row sm:items-end sm:justify-between">
              <div>
                <h2 id="auction-listings-heading" className="font-semibold">Auction listings</h2>
                <p className="text-sm text-muted-foreground">Representative rows, ordered by recent activity</p>
              </div>
              <TabsList>
                <TabsTrigger value="all" data-state="active">All auctions</TabsTrigger>
                <TabsTrigger value="equipment">Equipment</TabsTrigger>
                <TabsTrigger value="materials">Materials</TabsTrigger>
              </TabsList>
            </div>
            <TabsContent className="mt-0">
              <Card className="overflow-hidden">
                <Table>
                  <TableHeader>
                    <TableRow className="bg-muted/40 hover:bg-muted/40">
                      <TableHead className="w-[32%] pl-6">Item</TableHead>
                      <TableHead>Seller</TableHead>
                      <TableHead>Quantity</TableHead>
                      <TableHead>Current bid</TableHead>
                      <TableHead>Buyout</TableHead>
                      <TableHead>Status</TableHead>
                      <TableHead className="pr-6 text-right">Updated</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {auctions.map((auction) => (
                      <TableRow key={`${auction.item}-${auction.seller}`}>
                        <TableCell className="py-4 pl-6">
                          <div className="font-medium">{auction.item}</div>
                          <div className="text-xs text-muted-foreground">{auction.details}</div>
                        </TableCell>
                        <TableCell className="text-muted-foreground">{auction.seller}</TableCell>
                        <TableCell>{auction.quantity}</TableCell>
                        <TableCell className="font-medium">{auction.price}</TableCell>
                        <TableCell>{auction.buyout}</TableCell>
                        <TableCell>
                          <Badge variant={statusVariant[auction.status]}>{auction.status}</Badge>
                        </TableCell>
                        <TableCell className="pr-6 text-right text-xs text-muted-foreground">
                          {auction.updated}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
                <div className="flex items-center justify-between border-t bg-muted/20 px-6 py-4 text-sm">
                  <span className="text-muted-foreground">Showing 6 of 12,480 sample listings</span>
                  <Button type="button" variant="ghost" size="sm" className="gap-1">
                    View all
                    <ArrowUpRight className="size-3.5" aria-hidden="true" />
                  </Button>
                </div>
              </Card>
            </TabsContent>
            <TabsContent className="mt-0">
              <Card className="p-8 text-center text-sm text-muted-foreground">
                Equipment filters are represented in this static preview.
              </Card>
            </TabsContent>
            <TabsContent className="mt-0">
              <Card className="p-8 text-center text-sm text-muted-foreground">
                Material filters are represented in this static preview.
              </Card>
            </TabsContent>
          </Tabs>
        </section>
      </div>
    </main>
  )
}

export default App
