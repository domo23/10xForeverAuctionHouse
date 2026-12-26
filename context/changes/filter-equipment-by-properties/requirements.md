# Filter equipment by properties
As a user I want to be able to filter equipment by advanced set of filters. Default and main search should be text search as it is now.

Enchant filtering is not in scope for this change and will be handled separately.

All filters are evaluated server-side. Text search, category selection, equipment filters, common filters, and stat groups are combined into one query, and pagination is applied after filtering.

The API uses database-native values: price is sent as copper, weapon speed is in seconds, weapon damage is in integer damage points, DPS uses two decimal places, and item levels are integers. The frontend may provide a gold/silver/copper input for buyout ranges, but converts the entered range to copper before sending it to the backend. Weapon-only filters match only items with non-null weapon fields.

Bind types and quality values use fixed canonical mappings owned by the backend. The backend exposes the mapping as filter metadata, including stable API values and display labels; the frontend does not hardcode these mappings.

Filtering is performed per auction listing using its exact `(item_id, bonus_id)` variant. If exact-variant metadata is unavailable, the backend falls back to the base `(item_id, 0)` variant. Results remain auction listings rather than being grouped into unique items or variants.

The frontend keeps filter values in local state and sends them together through a single Apply action. Applying filters resets pagination to the first page and submits text search, category, and all advanced filters as one query.

The frontend and backend both validate filters. Requests with min greater than max, negative price/level/damage values, non-finite weights, empty groups, or unknown metadata/stat codes are rejected with structured validation errors (HTTP 400). Existing results remain visible until the user corrects the filters.

Multiple weighted-sum groups are allowed. The user selects which weighted-sum group is the primary sort score and chooses ascending or descending direction.

When weighted scores are equal, results are ordered by buyout ascending and then auction ID ascending.

Applying a new filter query shows a loading state. Successful queries show matching results or an explicit empty state. Initial request failures show a retry action; failures after results are loaded preserve the last successful rows and show an error. Freshness/staleness indicators remain visible.

## Filter definition
### Equipment categories
The canonical category values come from the existing `item_categories` table. The requirements must use these exact labels:

1. Weapons
- One-Hand Axe
- Main Hand Axe
- Two-Hand Axe
- Ranged Bow
- Ranged Gun
- One-Hand Mace
- Main Hand Mace
- Two-Hand Mace
- Two-Hand Polearm
- One-Hand Sword
- Main Hand Sword
- Two-Hand Sword
- Two-Hand Staff
- One-Hand Fist Weapon
- Main Hand Fist Weapon
- Off Hand Fist Weapon
- One-Hand Dagger
- Main Hand Dagger
- Thrown
- Ranged Crossbow
- Ranged Wand
- Two-Hand Fishing Pole

2. Armors
- Head Cloth
- Shoulder Cloth
- Chest Cloth
- Waist Cloth
- Legs Cloth
- Feet Cloth
- Wrist Cloth
- Hands Cloth
- Back Cloth
- Head Leather
- Shoulder Leather
- Chest Leather
- Waist Leather
- Legs Leather
- Feet Leather
- Wrist Leather
- Hands Leather
- Head Mail
- Shoulder Mail
- Chest Mail
- Waist Mail
- Legs Mail
- Feet Mail
- Wrist Mail
- Hands Mail
- Head Plate
- Shoulder Plate
- Chest Plate
- Waist Plate
- Legs Plate
- Feet Plate
- Wrist Plate
- Hands Plate
- Off Hand Shield

3. Miscellaneous
- Bag
- Bag Soul Bag
- Bag Herb Bag
- Bag Enchanting Bag
- Bag Reagent Bag
- Bag Quiver
- Bag Ammo Pouch
- Miscellaneous Neck
- Miscellaneous Shirt
- Miscellaneous Finger
- Miscellaneous Trinket
- Miscellaneous Tabard
- Miscellaneous Chest
- Miscellaneous Held In Off-hand
- Relic Libram
- Relic Idol
- Relic Totem

### Equipment filters
- attack speed
- weapon damage
- dps
- material
    - Cloth
    - Leather
    - Mail
    - Plate

### Common filters
- price (range)
- item level (range)
- required level (range)
- bind type
- quality

### Stat filters
Stat filters are additional filters allowing user to better describe what to show. I want to be able create groups of filters. Each group has logical type:
- and (min, max)
- not (min, max)
- weighted sum (weight, min, max)
Each group can have more than one stat filter. Stat filters come from the `stat_types` table, for example `SPELL_POWER` and `STRENGTH`.

The backend exposes the existing `stat_types` table through an endpoint. The frontend uses that endpoint to present the known supported stat list instead of hardcoding stat names.

All stat groups are combined with AND. Every condition in an `and` group must match. A `not` group excludes an item when any of its conditions matches. A `weighted sum` group calculates a score from its stat filters, may apply its min/max bounds to that score, and provides the sort score.

Min and max bounds are inclusive. A missing stat does not satisfy a bounded condition. An `and` condition without min or max requires the item to have that stat with any value. A `not` condition without min or max excludes any item that has that stat, regardless of value. Statistics in a `weighted sum` group do not have to be present when the group has no min or max. A missing weight defaults to 1.

#### Group definition
1. and
An `and` group requires every listed statistic condition to match. For example, a Strength minimum of 5 requires an item to have Strength of at least 5.

2. not
A `not` group excludes an item when any listed statistic condition matches.

3. weighted sum
A `weighted sum` group assigns weights to statistics, calculates a score for each item, and makes that score available for sorting.

Examples

1. Here is example of 2 filter groups. First group sets requirement of minimal statistics for item. Second sets weights for sorting.

And
SPELL_POWER min 5
INTELLECT min 5

weighted sum
SPELL_POWER weight 1
INTELLECT weight 2
STAMINA weight 1

2. Here is example of item which has spell power min 5, without spirit on it.
And
SPELL_POWER min 5

Not
SPIRIT

## Pre-implementation deliverables

- Create a Storybook mockup covering the equipment filter UI, stat-group builder, Apply action, validation errors, loading state, empty state, retry state, and populated results.
- Define and review the API specification before implementation, including filter request/response schemas, filter metadata endpoints, validation errors, pagination, sorting, and weighted-score fields.

## Acceptance criteria

- Backend/API tests cover combined text, category, equipment, common, and stat filters, including inclusive ranges and open-ended conditions.
- Backend/API tests cover `and`, `not`, and weighted-sum groups, including missing stats, default weights, selected sort direction, weighted-score tie-breakers, and pagination after filtering.
- Backend/API tests cover exact-variant metadata with base-variant fallback.
- Backend/API tests verify structured validation errors for invalid ranges, negative values, empty groups, and unknown metadata/stat codes.
- Frontend tests cover loading, empty, retry, subsequent-error, freshness, Apply behavior, and filter metadata rendering.