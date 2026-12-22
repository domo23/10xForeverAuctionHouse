# Umbral tooltip option catalog (sample)

Source: `umbral-tooltip-samples.json` — 480 tooltips from `/api/forever/v1/item/{id}/tooltip?region=eu&house=111&bkey=…`, sampled up to 3 per (cls, sub, inv) group (120 groups) plus up to 3 per variant suffix (49). Item base/variant mix, not exhaustive: rare stats (e.g. crit, dodge, parry, block) may be missing.

## 1. Stat lines (`+N <Stat>`, color `g`) — 20 distinct

| Stat label | Occurrences | Example |
|---|---|---|
| Stamina | 114 | `+6 Stamina` |
| Spirit | 63 | `+11 Spirit` |
| Strength | 56 | `+3 Strength` |
| Intellect | 52 | `+17 Intellect` |
| Agility | 45 | `+3 Agility` |
| Spell Power | 44 | `+9 Spell Power` |
| Spell Healing | 28 | `+83 Spell Healing` |
| Spell Damage | 27 | `+28 Spell Damage` |
| Defense | 19 | `+2 Defense` |
| Attack Power | 11 | `+2 Attack Power` |
| Arcane Resistance | 10 | `+2 Arcane Resistance` |
| Fire Resistance | 9 | `+12 Fire Resistance` |
| Shadow Resistance | 9 | `+18 Shadow Resistance` |
| Nature Resistance | 9 | `+7 Nature Resistance` |
| Frost Resistance | 6 | `+15 Frost Resistance` |
| Health Per 5 Sec. | 3 | `+8 Health Per 5 Sec.` |
| Mana Regeneration per 5 sec | 3 | `+6 Mana Regeneration per 5 sec` |
| Fishing Skill | 2 | `+5 Fishing Skill` |
| Hit | 1 | `+10 Hit` |
| Shadow Damage | 1 | `+14 Shadow Damage` |

## 2. Other line categories

Non-stat lines grouped by role (numbers replaced by N for free text).

### sell_price (460 lines, 1 distinct)

- `Sell Price:` × 460

### slot_or_type (377 lines, 30 distinct)

- `Chest` × 30
- `Two-Hand` × 27
- `Back` × 25
- `Legs` × 24
- `Feet` × 23
- `Hands` × 23
- `Wrist` × 22
- `Shoulder` × 22
- `Head` × 21
- `Bag` × 20
- `Waist` × 20
- `Main Hand` × 18
- `One-Hand` × 17
- `Ranged` × 13
- `Finger` × 12
- `Off Hand` × 11
- `Neck` × 9
- `Held In Off-hand` × 8
- `Relic` × 8
- `Ammo` × 6
- `Shirt` × 3
- `Trinket` × 3
- `Thrown` × 3
- `Scarce` × 2
- `This Item Begins a Quest` × 2
- … 5 more

### required_level (370 lines, 56 distinct)

- `Requires Level 40` × 19
- `Requires Level 50` × 17
- `Requires Level 45` × 16
- `Requires Level 51` × 12
- `Requires Level 60` × 12
- `Requires Level 39` × 11
- `Requires Level 10` × 11
- `Requires Level 53` × 11
- `Requires Level 47` × 10
- `Requires Level 23` × 10
- `Requires Level 30` × 10
- `Requires Level 57` × 10
- `Requires Level 56` × 9
- `Requires Level 44` × 9
- `Requires Level 20` × 9
- `Requires Level 54` × 9
- `Requires Level 55` × 9
- `Requires Level 38` × 9
- `Requires Level 24` × 8
- `Requires Level 22` × 8
- `Requires Level 5` × 8
- `Requires Level 25` × 7
- `Requires Level 35` × 7
- `Requires Level 52` × 7
- `Requires Level 31` × 7
- … 31 more

### item_level (358 lines, 59 distinct)

- `Item Level 44` × 13
- `Item Level 55` × 13
- `Item Level 56` × 12
- `Item Level 28` × 11
- `Item Level 58` × 11
- `Item Level 50` × 11
- `Item Level 65` × 11
- `Item Level 62` × 10
- `Item Level 43` × 10
- `Item Level 45` × 9
- `Item Level 52` × 9
- `Item Level 61` × 9
- `Item Level 49` × 9
- `Item Level 35` × 9
- `Item Level 59` × 9
- `Item Level 30` × 8
- `Item Level 29` × 8
- `Item Level 1` × 8
- `Item Level 25` × 8
- `Item Level 27` × 8
- `Item Level 15` × 7
- `Item Level 57` × 7
- `Item Level 10` × 7
- `Item Level 36` × 7
- `Item Level 60` × 7
- … 34 more

### binding (338 lines, 3 distinct)

- `Binds when equipped` × 334
- `Binds when used` × 3
- `Binds when picked up` × 1

### durability (271 lines, 20 distinct)

- `Durability 85 / 85` × 30
- `Durability 40 / 40` × 25
- `Durability 50 / 50` × 22
- `Durability 70 / 70` × 22
- `Durability 55 / 55` × 20
- `Durability 35 / 35` × 20
- `Durability 25 / 25` × 20
- `Durability 30 / 30` × 20
- `Durability 75 / 75` × 19
- `Durability 60 / 60` × 18
- `Durability 45 / 45` × 17
- `Durability 65 / 65` × 13
- `Durability 100 / 100` × 6
- `Durability 80 / 80` × 5
- `Durability 20 / 20` × 5
- `Durability 115 / 115` × 3
- `Durability 16 / 16` × 2
- `Durability 200 / 200` × 2
- `Durability 120 / 120` × 1
- `Durability 105 / 105` × 1

### armor (224 lines, 133 distinct)

- `38 Armor` × 8
- `54 Armor` × 7
- `30 Armor` × 6
- `107 Armor` × 5
- `23 Armor` × 4
- `39 Armor` × 4
- `58 Armor` × 4
- `60 Armor` × 4
- `434 Armor` × 4
- `73 Armor` × 3
- `48 Armor` × 3
- `31 Armor` × 3
- `33 Armor` × 3
- `82 Armor` × 3
- `239 Armor` × 3
- `29 Armor` × 3
- `16 Armor` × 3
- `72 Armor` × 3
- `397 Armor` × 3
- `117 Armor` × 3
- `27 Armor` × 2
- `41 Armor` × 2
- `74 Armor` × 2
- `90 Armor` × 2
- `89 Armor` × 2
- … 108 more

### other_text (92 lines, 16 distinct)

- `+N Stamina` × 27
- `+N Strength` × 15
- `+N Intellect` × 14
- `+N Agility` × 11
- `+N Spirit` × 7
- `May be placed over a Fish Bowl to replace it. All camping features share a cooldown of N hour. (N Hr Cooldown)` × 3
- `Chest` × 3
- `Dark runes skitter across the surface.` × 3
- `Legs` × 2
- `Waist` × 1
- `Hands` × 1
- `Head` × 1
- `Feet` × 1
- `Trinket` × 1
- `Deploy a banner representing your chosen faction in the Desolace centaur war for N min. (N Min Cooldown)` × 1
- `Lasts for N hrs. You can only have the effect of one flask at a time. This effect persists through death. (N Sec Cooldown)` × 1

### weapon_dps (84 lines, 69 distinct)

- `(19.0 damage per second)` × 4
- `(9.6 damage per second)` × 3
- `(34.6 damage per second)` × 3
- `(19.7 damage per second)` × 2
- `(41.8 damage per second)` × 2
- `(18.3 damage per second)` × 2
- `(45.0 damage per second)` × 2
- `(10.7 damage per second)` × 2
- `Adds 1.5 damage per second` × 2
- `(6.8 damage per second)` × 2
- `(24.7 damage per second)` × 2
- `(15.6 damage per second)` × 1
- `(26.6 damage per second)` × 1
- `(16.7 damage per second)` × 1
- `(33.6 damage per second)` × 1
- `(40.4 damage per second)` × 1
- `(22.1 damage per second)` × 1
- `(10.6 damage per second)` × 1
- `(7.5 damage per second)` × 1
- `(3.8 damage per second)` × 1
- `(11 damage per second)` × 1
- `(8.2 damage per second)` × 1
- `(33.9 damage per second)` × 1
- `(23.0 damage per second)` × 1
- `(7.2 damage per second)` × 1
- … 44 more

### weapon_damage_range (79 lines, 67 distinct)

- `47 - 71 Damage` × 3
- `15 - 29 Damage` × 3
- `13 - 25 Damage` × 2
- `55 - 104 Damage` × 2
- `17 - 32 Damage` × 2
- `1 - 3 Damage` × 2
- `45 - 69 Damage` × 2
- `57 - 107 Damage` × 2
- `6 - 13 Damage` × 2
- `67 - 101 Damage` × 2
- `29 - 55 Damage` × 1
- `46 - 87 Damage` × 1
- `21 - 39 Damage` × 1
- `75 - 113 Damage` × 1
- `84 - 126 Damage` × 1
- `26 - 49 Damage` × 1
- `43 - 81 Damage` × 1
- `10 - 20 Damage` × 1
- `110 - 166 Damage` × 1
- `9 - 15 Damage` × 1
- `105 - 158 Damage` × 1
- `19 - 36 Damage` × 1
- `11 - 20 Damage` × 1
- `54 - 102 Damage` × 1
- `48 - 73 Damage` × 1
- … 42 more

### use_effect (68 lines, 58 distinct)

- `Use: Heals N damage over N sec.` × 4
- `Use: Teaches you how to summon this companion.` × 3
- `Use: Restores N health over N sec.  Must remain seated while eating. If you spend at least N sec eating, you will become well fed and gain N Attack Power for N min. Additionally, experience gained from kills is increased by N%. (N Sec Cooldown)` × 2
- `Use: Restores N health over N sec.  Must remain seated while eating. (N Sec Cooldown)` × 2
- `Use: Restores N to N health. (N Min Cooldown)` × 2
- `Use: Dispels Polymorph effects on a friendly target.  Also restores N to N Health and N to N Mana. (N Min Cooldown)` × 2
- `Use: Places a Fishing Rack that grants the ability to catch uncommon fish for N hour, provides Fishing Skill lures, and provides all of the benefits of a Fish Bowl. Requires a Campfire nearby.` × 2
- `Use: Increases Spell Damage by N for N sec. (N Min Cooldown)` × 1
- `Use: Increases your resistance to all schools of magic by N for N min. (N Min Cooldown)` × 1
- `Use: Restores N health over N sec.  Must remain seated while eating. If you spend at least N sec eating, you will become well fed and gain N Stamina for N min. Additionally, experience gained from kills is increased by N%. (N Sec Cooldown)` × 1
- `Use: Restores N health over N sec.  Must remain seated while eating. If you spend at least N sec eating, you will become well fed and gain N Intellect for N min. Additionally, experience gained from kills is increased by N%. (N Sec Cooldown)` × 1
- `Use: Restores N health over N sec.  Must remain seated while eating.  If you spend at least N seconds eating you will become well fed and gain N Stamina and Spirit for N min.  Also packs quite a kick... (N Sec Cooldown)` × 1
- `Use: Combine the Ace through Eight of Portals to complete the set.` × 1
- `Use: Combine the Ace through Eight of Beasts to complete the set.` × 1
- `Use: Inflicts N to N Fire damage and stuns targets in a N yd radius for N sec. Any damage will break the effect. (N Min Cooldown)` × 1
- `Use: Reflects Frost spells back at their caster for N sec. (N Min Cooldown)` × 1
- `Use: Increases the target's Strength by N for N min. (N Sec Cooldown)` × 1
- `Use: Magically open a lock of difficulty N or lower.` × 1
- `Use: Increases the target's Agility by N for N min. (N Sec Cooldown)` × 1
- `Use: Causes nearby players to dance. (N Min Cooldown)` × 1
- `Use: Transforms caster to look like a member of the opposing faction. (N Min Cooldown)` × 1
- `Use: Attaches a chain to your weapon, making it impossible to disarm.` × 1
- `Use: Permanently increase the Stamina value by N and the Armor value by N of an item worn on the chest, legs, hands or feet. (N Sec Cooldown)` × 1
- `Use: Attaches a Thorium Spike to your shield that deals damage every time you block with it.` × 1
- `Use: Increases Intellect and Spirit by N for N hour. (N Sec Cooldown)` × 1
- … 33 more

### required_skill_or_other (50 lines, 11 distinct)

- `Requires Engineering (N)` × 12
- `Requires Fishing (N)` × 8
- `Requires First Aid (N)` × 7
- `Requires Blacksmithing (N)` × 5
- `Requires Leatherworking (N)` × 4
- `Requires Cooking (N)` × 3
- `Requires Alchemy (N)` × 3
- `Requires Tailoring (N)` × 3
- `Requires Enchanting (N)` × 3
- `Requires Tribal Leatherworking` × 1
- `Requires Gnomish Engineer` × 1

### crafting_reagent_flag (29 lines, 1 distinct)

- `Crafting Reagent` × 29

### crafted_item_name (23 lines, 23 distinct)

- `Skywall Souffle` × 1
- `Pincer Bites` × 1
- `Egg Nog` × 1
- `Raptor Hide Belt` × 1
- `Frostsaber Leggings` × 1
- `Green Whelp Armor` × 1
- `Elixir of Shadow Power` × 1
- `Elixir of Strength` × 1
- `Superior Frenzy Potion` × 1
- `Earthenweave Gloves` × 1
- `Filigreed Shadow Circlet` × 1
- `Brightcloth Robe` × 1
- `Silvered Bronze Leggings` × 1
- `Polished Steel Boots` × 1
- `Barbaric Iron Breastplate` × 1
- `EZ-Thro Tru-Trigger` × 1
- `Minor Recombobulator` × 1
- `EZ-Thro Mana Bomb` × 1
- `Clever Poultice` × 1
- `Superior Healing Potion` × 1
- `Mageweave Bandage` × 1
- `Fishing Rack` × 1
- `Fishing Hut` × 1

### reagents (23 lines, 23 distinct)

- `Reagents: Small Egg (N), Simple Flour` × 1
- `Reagents: Crawler Claw, Simple Flour` × 1
- `Reagents: Small Egg, Ice Cold Milk, Holiday Spirits, Holiday Spices` × 1
- `Reagents: Raptor Hide (N), Heavy Leather (N), Fine Thread (N)` × 1
- `Reagents: Rugged Leather (N), Frostsaber Leather (N), Rune Thread` × 1
- `Reagents: Green Whelp Scale (N), Heavy Leather (N), Fine Thread (N)` × 1
- `Reagents: Ghost Mushroom (N), Crystal Vial` × 1
- `Reagents: Wild Steelbloom (N), Goldthorn, Leaded Vial` × 1
- `Reagents: Blindweed (N), Firebloom (N), Crystal Vial` × 1
- `Reagents: Bolt of Runecloth (N), Essence of Earth, Rune Thread` × 1
- `Reagents: Bolt of Silk Cloth (N), Fine Thread (N), Cerulean Dye (N), Shadowgem (N)` × 1
- `Reagents: Bolt of Runecloth (N), Gold Bar (N), Rune Thread` × 1
- `Reagents: Bronze Bar (N), Silver Bar (N), Coarse Grinding Stone (N)` × 1
- `Reagents: Steel Bar (N), Citrine, Lesser Moonstone, Heavy Grinding Stone (N)` × 1
- `Reagents: Iron Bar (N), Heavy Grinding Stone (N)` × 1
- `Reagents: Truesilver Bar, Viridian Dye` × 1
- `Reagents: Bronze Tube, Whirring Bronze Gizmo (N), Medium Leather (N), Moss Agate` × 1
- `Reagents: Delicate Arcanite Converter, Thorium Bar (N), Runecloth, EZ-Thro Shell` × 1
- `Reagents: Murloc Fin, Soothing Spices, Thunder Ale` × 1
- `Reagents: Crystal Vial, Soothing Spices, Sungrass` × 1
- `Reagents: Mageweave Cloth` × 1
- `Reagents: Simple Wood (N), Crystal Vial, Raw Mithril Head Trout (N)` × 1
- `Reagents: Simple Wood (N), Bolt of Runecloth (N), Seasonal Fish Steaks` × 1

### teaches (21 lines, 21 distinct)

- `Teaches you how to cook Skywall Souffle.` × 1
- `Teaches you how to cook Pincer Bites.` × 1
- `Teaches you how to make Egg Nog.` × 1
- `Teaches you how to craft a Raptor Hide Belt.` × 1
- `Teaches you how to craft Frostsaber Leggings.` × 1
- `Teaches you how to craft Green Whelp Armor.` × 1
- `Teaches you how to make an Elixir of Shadow Power.` × 1
- `Teaches you how to craft Elixir of Strength.` × 1
- `Teaches you how to craft Superior Frenzy Potion.` × 1
- `Teaches you how to craft Earthenweave Gloves.` × 1
- `Teaches you how to craft Filigreed Shadow Circlet.` × 1
- `Teaches you how to sew a Brightcloth Robe.` × 1
- `Teaches you how to make Silvered Bronze Leggings.` × 1
- `Teaches you how to make Polished Steel Boots.` × 1
- `Teaches you how to make a Barbaric Iron Breastplate.` × 1
- `Teaches you how to make EZ-Thro Tru-Trigger.` × 1
- `Teaches you how to make a Minor Recombobulator.` × 1
- `Teaches you how to make EZ-Thro Mana Bomb.` × 1
- `Teaches you how to make a Clever Poultice.` × 1
- `Teaches you how to make a Superior Healing Potion.` × 1
- `Teaches you how to make a Mageweave Bandage.` × 1

### bag_slots (20 lines, 18 distinct)

- `6 Slot Bag` × 2
- `8 Slot Ammo Pouch` × 2
- `10 Slot Bag` × 1
- `10 Slot Quiver` × 1
- `8 Slot Quiver` × 1
- `14 Slot Quiver` × 1
- `14 Slot Ammo Pouch` × 1
- `32 Slot Soul Bag` × 1
- `30 Slot Soul Bag` × 1
- `24 Slot Soul Bag` × 1
- `20 Slot Enchanting Bag` × 1
- `26 Slot Enchanting Bag` × 1
- `32 Slot Enchanting Bag` × 1
- `12 Slot Herb Bag` × 1
- `26 Slot Herb Bag` × 1
- `20 Slot Reagent Bag` × 1
- `12 Slot Reagent Bag` × 1
- `14 Slot Reagent Bag` × 1

### equip_effect (17 lines, 12 distinct)

- `Equip: Increases ranged attack speed by N%.` × 6
- `Equip: When struck by a melee attacker, that attacker has a N% chance of being put to sleep for N sec.  Only affects enemies level N and below.` × 1
- `Equip: Water breathing lasts N% longer than normal.` × 1
- `Equip: Chance to strike your ranged target with a Shadowbolt for N Shadow damage.` × 1
- `Equip: Reduces the cooldown of your Swiftmend spell by N sec.` × 1
- `Equip: Increases the damage of your Moonfire spell by up to N` × 1
- `Equip: Your Lacerate hits have a N% chance to reset the cooldown on Primal Bite.` × 1
- `Equip: Increases damage done by Chain Lightning and Lightning Bolt by up to N` × 1
- `Equip: Increases the critical strike chance of your Lesser Healing Wave spell by N%.` × 1
- `Equip: Increases the critical strike chance of your Holy Shock spell by N%.` × 1
- `Equip: Increases the Block Value of your shield by N% while Holy Shield is active.` × 1
- `Equip: Increases the melee attack power bonus of your Seal of the Crusader by N and the Holy damage increase of your Judgement of the Crusader by N` × 1

### unique (14 lines, 2 distinct)

- `Unique` × 10
- `Unique-Equipped` × 4

### flavor_text (8 lines, 7 distinct)

- `A pending crafting order. Acquire the requested items and deliver them to the customer for a reward.` × 2
- `Thro mo mo tar!` × 1
- `Miners need a mining pick for digging.` × 1
- `A small spark of the Titans' power, enough to power an Arcane Forge.` × 1
- `Anyone can use grenades with EZ-Thro!` × 1
- `EZ to use and almost never misfires!` × 1
- `Available from enchanting vendors.` × 1

### class_restriction (4 lines, 2 distinct)

- `Classes: Warlock` × 3
- `Classes: Mage` × 1

### proc_effect (3 lines, 3 distinct)

- `Chance on hit: Sends a shadowy bolt at the enemy causing 30 Shadow damage.` × 1
- `Chance on hit: Next spell cast within 4 sec will cast instantly.` × 1
- `Chance on hit: Poisons target for 30 Nature damage every 6 sec for 30 sec.` × 1

### profession_rank (2 lines, 2 distinct)

- `Journeyman` × 1
- `Artisan` × 1

## 3. Structured `meta` fields

`ilvl` (480), `binding` (480), `class` (480), `inv` (480), `cls` (480), `sub` (480)
