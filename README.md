# TheKillPlugin

**This plugin is provided as-is, only for a specific version, and compatibility with other versions or plugins isn't guaranteed. Continuous maintenance or feature requests aren't promised. MIT lets you fork and modify it yourself.**

**A server management suite for Paper 26.3 and Java 25.** Kill sword, mute system, server pause, resource pack push, player protection, and offline player data lookup — configured from `config.yml` and `messages.yml`.

You can check it out at https://modrinth.com/plugin/thekill

## Features

### Kill Sword (`/thekill kill give`)
- Netherite sword named **The Kill**, unbreakable, no enchantments required.
- Left-click kills the target via plugin logic, not vanilla damage. Works through blocks, at range (ray trace up to 512 blocks), and against Creative / Spectator players (temporarily switched to Survival before `setHealth(0)`).
- Right-click looking up pauses the server. Right-click looking down toggles entity glow for yourself.
- Custom kill broadcast; vanilla death messages are suppressed to avoid duplicates.
- Access is controlled by `allowed-players`, `only-players`, `force-mode`, and `global-enabled`.

### Kick / Ban Sword (`/thekill kickban give`)
- Diamond sword, unbreakable, yellow name.
- Left-click: permanent name ban with a custom ban screen, then kick.
- Right-click: kick with a custom kick screen.
- Whitelist: `kickban-players`.

### Mute System
- `/thekill speak mute|unmute|toggle|list`, plus `/mute`, `/unmute`, `/mtoggle` shortcuts.
- Blocks chat (`AsyncChatEvent`) and speaking commands (`/say`, `/me`, `/msg`, `/tell`, `/tellraw`, `/teammsg`, `/tm`, and others).
- Whitelist: `speak-players`; muted list: `muted-players`.

### Server Pause / Resume
- Triggered by Kill Sword right-click looking up, or console `/thekill server stop|start`.
- Freezes player movement, vehicles, mobs, redstone, pistons, fire, growth, block physics, chat, commands, block break/place, interactions, containers, drops, consumption, and offhand swap.
- Command blocks are blocked from running commands (and cannot run `/thekill` at all).
- Repair players are exempt; `/thekill repair on|off|list` manages them. The repair list is cleared on resume.

### Resource Pack / Data Pack Push (`/thekill package`)
- Push any `.zip` from `plugins/TheKillPlugin/packages/` to one player, a selector, or the whole server.
- Modes: `now` (immediate), `join` (check on every login), `nextjoin` (one-shot on next login).
- `--must` kicks players who decline or fail to download, with the reason `未接受服务器数据包或材质包`.
- Built-in HTTP server serves the files. `package-http-enabled` defaults to **`false`**; set it to `true` and set `package-host` to your public IP or domain before using this feature.
- `/thekill package list` shows push status per pack, including the timestamp for `now` pushes.

### Entity Glow (`/thekill see`)
- `/thekill see on|off|list` for players; `/thekill see forceon|forceoff|forcelist` for console.
- Uses a per-player scoreboard team `thekill_glow` and `entity.setGlowing(true)`; refreshed every 20 ticks.
- Console-forced glow cannot be turned off by the player.

### Command Block Management (`/thekill cb`)
- `/thekill cb list` scans loaded chunks and prints type, environment, coordinates, mode, conditional state, command, and last output, with clickable clear links.
- `/thekill cb air` removes all loaded command blocks (console only).
- `/thekill cb allow add|del|list` manages the CB whitelist (console only).

### Vanilla Command Replacement
- `ban`, `kick`, `ban-ip`, `tempban`, `tempban-ip` are intercepted by `CommandInterceptor` instead of being declared in `plugin.yml`.
- Toggle each command via `replacement-commands` in `config.yml`.
- `tempban` / `tempban-ip` accept both `<player> <time>` and `<time> <player>`.
- Supports `/tb` and `/tbi` aliases.
- IP bans support IPv4 and IPv6. Temporary bans show total and remaining duration on login.

### Player Protection (`/thekill protect`)
- `/thekill protect add|del|list` (console only).
- Protected players cannot be targeted by other players' commands, melee attacks, mob targeting, or right-click interaction.
- The console and the protected player themselves are exempt.
- Command-block commands that mention a protected player are cancelled.

### Offline Player Data (`/thekill allplayerlist`)
- `/thekill allplayerlist` lists every player who has ever joined.
- `/thekill allplayerlist <player|@selector>` queries a specific player.
- Shows UUID, last IP, total playtime, last login time, last session playtime, and effective resource packs.
- Does **not** include the `| SERVER |` prefix, so the output stays clean for copying.

## Requirements

- **Server:** Paper 26.3. Paper 26.3 builds are still marked alpha; test on a staging server before production[reference:1].
- **Java:** 25.
- **Build:** Maven, `mvn clean package`.

## Installation

1. Download the latest `TheKillPlugin-3.0.jar`.
2. Place it in `plugins/`.
3. Start the server once to generate `config.yml` and `messages.yml`.
4. Edit `config.yml`:
   - Set `package-http-enabled: true` and `package-host` to your public IP or domain **only if** you plan to use resource pack push.
   - Add players to `allowed-players`, `kickban-players`, `speak-players`, etc. as needed.
5. Restart the server.

> `saveResource(..., false)` does not overwrite existing files. If you are upgrading from an older build, delete `plugins/TheKillPlugin/config.yml` and `messages.yml` to regenerate the new keys, or add the missing keys manually.

## Commands

| Command | Console | Players | Description |
|---|---|---|---|
| `/thekill help` | yes | yes | Show help |
| `/thekill kill give [player]` | yes | kill whitelist | Give Kill Sword |
| `/thekill kickban give [player]` | yes | kickban whitelist | Give Kick/Ban Sword |
| `/thekill speak mute\|unmute\|toggle <player>` | yes | speak whitelist | Mute management |
| `/mute`, `/unmute`, `/mtoggle` | yes | speak whitelist | Shortcut mute commands |
| `/thekill server stop\|start` | yes | no | Pause / resume server |
| `/thekill repair on\|off\|list` | yes | no | Repair player management |
| `/thekill see on\|off\|list` | yes | see whitelist | Entity glow |
| `/thekill see forceon\|forceoff\|forcelist` | yes | no | Forced glow |
| `/thekill cb list\|air\|allow` | yes | CB whitelist | Command block management |
| `/thekill package ...` | yes | no | Resource pack push |
| `/thekill protect ...` | yes | no | Player protection |
| `/thekill allplayerlist ...` | yes | no | Offline player data |
| `/thekill reload` | yes | no | Reload config |
| `/thekill unload` | yes | no | Unload plugin |

You can check the details in the game's help subcommand.

## Configuration Notes

- `server-prefix`, `server-pause-prefix`, `server-resume-prefix` control the chat prefix.
- All player-facing text lives in `messages.yml` (including logs and help lines). No Chinese strings are hardcoded in Java.
- `protected-players` is checked by string-matching command arguments. Complex nested `/execute` or redirecting `/sudo` commands may need additional testing.
- `package-http-enabled: false` by default. Resource pack push returns a clear message until you enable it and restart.
- `package-host` defaults to `127.0.0.1`. Change it to your public IP or domain before pushing packs to real players.

## Short English Summary

TheKillPlugin is a Paper 26.3 / Java 25 server management suite. It provides a plugin-driven Kill Sword that bypasses vanilla damage, a mute system that also blocks `/say` and `/msg`, a global server pause that freezes movement, redstone, and command blocks, a resource pack push system with optional forced acceptance, per-player entity glow, command block scanning and clearing, vanilla command replacement for bans and kicks, player protection, and offline player data lookup. All text is configurable in `messages.yml`. Resource pack HTTP serving is disabled by default and must be enabled in `config.yml` along with a public host address. Paper 26.3 is currently alpha; test on a staging server first.
