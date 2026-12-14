# Residence

Residence is different from most protection plugins in that it allows users to protect their own homes without needing to bother the server administrator.

It supports a variety of protection types, including preventing movement through protected areas. All settings can be configured by the landowner, with limits defined by the admin.

---

## 🍴 About this fork

This is the **Lunluns-World fork** of [Zrips/Residence](https://github.com/Zrips/Residence), maintained for a Traditional Chinese multi-server network (Paper / Folia backends behind Velocity, MariaDB, Redis, XConomy, DiscordSRV and QuickShop-Hikari). It stays compatible with the official Residence API, so plugins built against official Residence keep working. Builds are published on the [Releases page](https://github.com/Lunluns-World/Residence/releases).

### What this fork adds

**Platform and storage**
- No external CMILib dependency; Paper and Folia support (`folia-supported: true`).
- YAML, MariaDB, MySQL or PostgreSQL storage, with migration both ways (see [Database storage and cross-server residences](#database-storage-and-cross-server-residences)).
- Cross-server residences: shared list, cross-server teleport, global residence limits, per-player count and size limits (`/res limit`), and an optional Redis bus (`Redis.*`) for real-time sync between backends.
- Import from GriefPrevention and Lands (`/resadmin migrate`).

**Residence auctions** (`/res auction`, `Auction.*`)
- Players auction their own residences; staff auction archived residences on behalf of the original owner.
- Bidding with confirmation, anti-sniping extensions, minimum increments, fees and relist cooldowns; refunds are idempotent.
- While an auction is active the residence is frozen: flags are backed up and suspended, and hoppers, pistons, renames, resizes, transfers and market actions are blocked.
- Settlement transfers the residence and its subzones to the winner and can optionally clear items or buildings.
- Announcements on every backend and to Discord.
- QuickShop shops inside an auctioned residence are frozen as well. This needs the Compat-Residence module from the [Lunluns-World QuickShop-Hikari fork](https://github.com/Lunluns-World/QuickShop-Hikari).

**Inactive owners and cleanup** (`/res cleanup`)
- Cross-server-safe `AutoCleanUp` based on the latest activity on any backend, with Plan and HuskSync activity import.
- Archived residences keep their flags and are restored automatically when the original owner returns.
- `nocleanup` flag and `/res cleanup keep` to preserve a residence permanently.
- Last-seen dates of owners and original owners in `/res info` and `/res list`.

**Audit and recovery**
- `/res co` (`/res audit`): CoreProtect-style lookup of residence changes, rollback and redo, recovery of deleted residences in a radius, and a block inspector.
- `/res flagundo` reverts the last flag change; `/res lockdown` locks a residence and restores its flags afterwards.

**GUIs and tools**
- `/res gui` residence browser (server filter, pins, likes, market), interactive market GUI (`/res market`) and admin panel (`/res adminpanel`).
- `/res nearby` radar, `/res visitors` live visitors, `/res hud` status bar, `/res stats` server dashboard.
- `/res preset` flag templates, `/res flagdiff` to compare and sync flags between residences, batch flag editing in the `/res list` GUI.
- `/res diagnose` permission health check with one-click fixes, `/res lagcheck` hopper, mob and item hotspot scan.
- `/res neighbor` lets selected players claim closer than the minimum residence gap.

**Flags**
- Automation flags: `hopper_in`, `hopper_out`, `hopper_pickup`, `hopper_cross_in`, `hopper_cross_out`, `minecart_in`, `minecart_out`, `minecart_pickup`, `minecart_cross_in`, `minecart_cross_out`, `dispense`, `dispense_cross`.
- Directional container access: `container_put`, `container_take`.
- Spawn flags: `animal_spawn_egg`, `monster_spawn_egg`, `trial_spawner`, `villager_convert`.

**Integrations**
- DiscordSRV (`Discord.*`, `/res discord`): residence create/delete, owner changes, raids, lag alerts, admin actions and auction events.
- PlaceholderAPI placeholders for residence limits, for use with shop plugins such as UltimateShop.

---

## 📜 Credit

Original plugin created by **bekvon** and later made premium with their permission to further development.

---

## 📦 Source and Downloads

- **This fork:** https://github.com/Lunluns-World/Residence ([Releases](https://github.com/Lunluns-World/Residence/releases))  
- **Official GitHub Source Code:** https://github.com/Zrips/Residence  
- **Premium Release on SpigotMC:** https://www.spigotmc.org/resources/11480/  
- **Precompiled Builds:** https://zrips.net/Residence/  

---

## ⚙️ Maven Setup

Residence is available via JitPack (https://jitpack.io/), making integration into your Maven project simple.

### Add the repository to your pom.xml:
```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>
```

### Add the dependency:
```xml
<dependency>
    <groupId>Residence</groupId>
    <artifactId>Residence</artifactId>
    <version>6.0.7.0</version>
    <scope>provided</scope>
</dependency>
```

This will include Residence in your project, allowing you to use its API and functionality directly.

---

## Database storage and cross-server residences

Residence uses YAML by default. For a shared database, set `Storage.Type` to `MARIADB`, `MYSQL`, or `POSTGRESQL` and configure `Host`, `Port`, `Database`, `Username`, and `Password`. Use port 5432 for a default PostgreSQL installation. A new server record can load the existing YAML save on its first start. Back up `plugins/Residence/Save` before changing the storage backend.

Enable `CrossServer.Enabled` on each backend, point all backends at the same database and table prefix, and give each one its own `CrossServer.ServerName`. The name must match the proxy's backend registration. For Velocity, enable its BungeeCord plugin messaging compatibility. [Velocity plugin messaging](https://docs.papermc.io/velocity/dev/plugin-messaging/#bungeecord-channel-compatibility)

- `/res list` includes the player's residences on other backends.
- `/res tp <server>:<residence>` sends the player to the destination backend. That backend applies its local Residence teleport rules.
- `/res gui` opens the Residence browser, with server filtering, owned residences, pins, likes, market access, and local management actions (including sell/rent market management). [ResidenceList](https://github.com/ArtformGames/ResidenceList) inspired the browser workflow.
- `/res market`, `/res market gui [all|sell|rent|myrent]`, and `/res market list [sell|rent]` open the interactive Market GUI for browsing, teleporting to inspect, buying, renting, renewing, toggling autopay, unrenting, and listing/unlisting owned residences (append `text` to `/res market list` for classic chat output).
- `CrossServer.GlobalResidenceLimit` shares the player residence limit across the configured backends.
- `CrossServer.ServerDisplayNames` maps backend server IDs (e.g. `server-1: "&aSurvival 1"`) to friendly display names shown in `/res gui`, `/res list`, and teleport messages (hot-reloadable via `/res reload config`).
- Cross-server-safe `AutoCleanUp`: player join/quit activity is recorded monotonically in `res_player_activity` across all backends. `AutoCleanUp` uses the latest cross-server activity timestamp, skips unknown (`lastPlayed <= 0`) owners and residences with active renters, awaits LuckPerms offline permission checks fail-safely, preserves all residence/player flags when transferring (`AutoCleanUp.KeepFlagsOnTransfer: true`), and automatically restores ownership with original flags if the previous owner returns on any backend (`AutoCleanUp.AutoRestoreOnReturn: true`, tracked in `res_cleanup_reclaim` / `Save/cleanup_reclaim.yml`). Start each backend once before enabling `AutoCleanUp` so existing offline timestamps are seeded into the shared database.
- `Global.Optimizations.KeepFlagsOnOwnerTransfer` (default `true`): preserves existing residence & player flags by default when transferring ownership via `/res give`, `/resadmin setowner`, or `/resadmin setallowner` (pass `-resetflags` if you explicitly want to reset to defaults; `/res market buy` still resets flags for buyer safety).
- Cross-server per-player residence count & size limits (`/resadmin limit <player> <add|remove|set|reset|info> [res|x|y|z|size|subzones|rents|all] [amount]`): persisted atomically in `res_player_limits` (or `Save/player_limits.yml` in YAML mode), synced across backends, with numeric PlaceholderAPI placeholders (`%residence_user_maxres%`, `%residence_user_max_x%`, `%residence_user_max_y%`, `%residence_user_max_z%`, `%residence_user_extra_res%`, `%residence_user_extra_x%`, `%residence_user_extra_y%`, `%residence_user_extra_z%`, `%residence_user_extra_subzones%`, `%residence_user_extra_rents%`, `%residence_user_global_amount%`) for shop integrations such as UltimateShop.
- `Global.Bank.Enabled` (default `true`): can be set to `false` to disable `/res bank` and bank-based rent deductions cleanly.

## Import and export

Run the following commands from the server console.

| Command | Result |
| --- | --- |
| `resadmin migrate griefprevention preview [ClaimDataPath]` | Read GriefPrevention claim files and show the number of claims available to import. |
| `resadmin migrate griefprevention apply [ClaimDataPath]` | Import claim bounds, owner UUIDs, subdivisions, and supported trust levels. Review GP permission groups, delegation trust, and claim-block balances separately. |
| `resadmin migrate lands preview [JsonDirectory]` | Read Lands through its API when the plugin is loaded. A directory argument selects compatible JSON exports. |
| `resadmin migrate lands apply [JsonDirectory]` | Import supported chunk footprints and ownership. Review Lands trust roles before switching protection. The live importer skips lands with subareas. |
| `resadmin migrate db2yaml` | Export the active server's SQL save under `plugins/Residence/Exports/sql-*`. |
| `resadmin migrate yaml2db apply` | Write the loaded legacy data to a database that has no save for this server. |

---

## 📚 Documentation & Resources

- **Release Thread (SpigotMC):** https://www.spigotmc.org/resources/11480/  
- **Changelogs:** https://www.spigotmc.org/resources/11480/updates  
- **Official Documentation & Wiki:** https://www.zrips.net/residence/
