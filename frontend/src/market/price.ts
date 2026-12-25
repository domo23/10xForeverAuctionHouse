export function formatCopper(copper: number): string {
  const normalizedCopper = Math.max(0, Math.trunc(copper))
  const gold = Math.floor(normalizedCopper / 10_000)
  const silver = Math.floor((normalizedCopper % 10_000) / 100)
  const remainingCopper = normalizedCopper % 100

  if (normalizedCopper === 0) return '0c'

  return [
    gold > 0 ? `${gold}g` : null,
    silver > 0 ? `${silver}s` : null,
    remainingCopper > 0 ? `${remainingCopper}c` : null,
  ].filter(Boolean).join(' ')
}
