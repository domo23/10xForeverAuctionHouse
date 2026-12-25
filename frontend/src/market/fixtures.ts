export type MarketCategory = 'Consumables' | 'Equipment' | 'Trade goods'

export type MarketListing = {
  id: number
  itemName: string
  category: MarketCategory
  details: string
  seller: string
  quantity: number
  bidCopper: number
  buyoutCopper: number
}

export const marketSnapshotLastUpdated = '2 min ago'

export const marketListings: MarketListing[] = [
  {
    id: 101,
    itemName: 'Moonberry Juice',
    category: 'Consumables',
    details: '20 charges',
    seller: 'Ironforge Market',
    quantity: 42,
    bidCopper: 0,
    buyoutCopper: 12_390,
  },
  {
    id: 102,
    itemName: 'Glowing Brightwood Staff',
    category: 'Equipment',
    details: 'Item level 42',
    seller: 'Silverpine Traders',
    quantity: 1,
    bidCopper: 1_840_000,
    buyoutCopper: 2_200_000,
  },
  {
    id: 103,
    itemName: 'Runecloth',
    category: 'Trade goods',
    details: '20 pieces',
    seller: 'The Copper Kettle',
    quantity: 85,
    bidCopper: 875,
    buyoutCopper: 1_000,
  },
  {
    id: 104,
    itemName: 'Greater Arcane Elixir',
    category: 'Consumables',
    details: '5 minutes',
    seller: 'Alchemist Row',
    quantity: 16,
    bidCopper: 315_000,
    buyoutCopper: 360_000,
  },
  {
    id: 105,
    itemName: 'Black Dragonscale',
    category: 'Trade goods',
    details: '12 pieces',
    seller: 'Dustwallow Exchange',
    quantity: 12,
    bidCopper: 760_000,
    buyoutCopper: 900_000,
  },
  {
    id: 106,
    itemName: 'Gloves of the Dawn',
    category: 'Equipment',
    details: 'Plate · Item level 38',
    seller: 'Northwatch Goods',
    quantity: 1,
    bidCopper: 962_500,
    buyoutCopper: 1_250_000,
  },
  {
    id: 107,
    itemName: 'Minor Healing Potion',
    category: 'Consumables',
    details: 'Restores health',
    seller: 'Westfall Remedies',
    quantity: 20,
    bidCopper: 0,
    buyoutCopper: 90,
  },
  {
    id: 108,
    itemName: 'Copper Ore',
    category: 'Trade goods',
    details: 'Stack of 10',
    seller: 'The Copper Kettle',
    quantity: 10,
    bidCopper: 1,
    buyoutCopper: 10_000,
  },
]
