import type { Meta, StoryObj } from '@storybook/react-vite'

import { MarketDashboard } from './MarketDashboard'
import { marketListings } from './fixtures'

const meta = {
  title: 'Market/Market Dashboard',
  component: MarketDashboard,
  parameters: {
    docs: {
      description: {
        component: 'Fixture-backed visual contract for browsing, automatic pagination, freshness, and failure states.',
      },
    },
  },
} satisfies Meta<typeof MarketDashboard>

export default meta
type Story = StoryObj<typeof meta>

export const Default: Story = {
  args: { state: 'default' },
}

export const Populated: Story = {
  args: { state: 'populated' },
}

export const Loading: Story = {
  args: { state: 'loading' },
}

export const Empty: Story = {
  args: { state: 'empty', listings: [] },
}

export const Stale: Story = {
  args: { state: 'stale', snapshotLastUpdated: '1 hour ago' },
}

export const InitialError: Story = {
  args: { state: 'initial-error' },
}

export const LoadMoreError: Story = {
  args: { state: 'load-more-error', listings: marketListings },
}
