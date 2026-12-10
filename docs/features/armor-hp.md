# Armor HP System

Every armor block on your ship (and everything docked to it) contributes to a shared Armor HP pool. Incoming damage is absorbed by this pool before reaching reactor HP, with increasing bleed-through as armor integrity decreases.

## How It Works

- While any shield on the ship still has HP, Armor HP is neither spent nor used, even for hits outside the shield bubble.
- Once shields are down, damage that hits an armor block is absorbed by the pool. Hits on exposed non-armor blocks are not.
- While the pool is above the bleed-through start (default 90%), all post-armor damage is absorbed. Below it, a growing share bleeds through, up to 100% at an empty pool.
- Losing armor blocks in a fight does not change your maximum Armor HP until 10 seconds after the pool last took damage.
- Total Armor HP scales sub-linearly with armor (config `armor_hp_scaling_exponent`, default `0.75`; `1.0` is linear).

## Repairing

Repair beams fired by another ship restore Armor HP while they hit (config `armor_hp_repair_fraction_per_second`, default 5% per second per beam).

## Absorption Chambers

**Armor HP Absorption Chambers** lower the bleed-through start, so the pool absorbs all damage for longer:

- **Chamber 1** — 7.5 percentage points (config `armor_hp_absorption_effect_1_sub`, default `-7.5`).
- **Chamber 2** — another 7.5 points (config `armor_hp_absorption_effect_2_sub`, default `-7.5`).

## Configuration

All armor HP values can be tuned in `system_config.yml`. See the [Configuration](configuration.md) page for the full list of options.
