# sMaintenance

Maintenance mode plugin for Minecraft. Default language is Russian. English is available with `language: en`.

## Supported platforms

| Platform | Versions | Java |
| --- | --- | --- |
| Paper / Spigot / Folia | 1.8.8 to 26.3 | 8+ |
| Velocity | 3.x and 4.x | 17+ on 3.x, 25 on 4.x |

## Features

- Enable and disable maintenance with an optional timer and reason, schedule a start with countdown warnings, extend a running timer.
- Change the time left and the reason while maintenance is running, or schedule a start by the clock (`18:00`).
- Warnings with buttons before the timer ends; `on-timer-end: wait` keeps the server closed until an admin opens it.
- Whitelist by name, plus LuckPerms groups that bypass maintenance.
- Configurable kick and MOTD messages (MiniMessage), bossbar countdown and server list ping on Paper.
- Per-server maintenance and a global mode on Velocity, with players moved to fallback servers and queued back when a server reopens.
- Weekly and daily recurring windows, enable on startup, history of the last 50 enables with planned and actual duration.
- Discord webhook notifications and an audit log.
- PlaceholderAPI (Paper) and MiniPlaceholders (Velocity) support, public API and events on Paper.
- Control panel on Paper (`/maint gui`): time and reason presets, scheduling, live edits, whitelist.
- Optional Paper extras: view-only mode, limit on simultaneous bypass players.
- Update check through Modrinth and bStats metrics.

## Commands

Main command: `/maint` (aliases `/maintenance`, `/tech`). Run it without arguments to see usage.

## Settings added in 0.2.0

| Key | Meaning |
| --- | --- |
| `on-timer-end` | `open` ends maintenance when the timer runs out, `wait` stays closed until an admin opens the server |
| `end-warning-marks` | Seconds before the end when admins get a message with buttons |
| `gui.times`, `gui.reasons` | Panel presets on Paper, up to 6 each; empty `gui.reasons` uses the presets from the language file |

## License

GPL-3.0, see [LICENSE](LICENSE).
