
# 中文版本

# TheKillPlugin

***如果你需要联系开发者，可发至邮箱“Thekill.Plugin@outlook.com”***

**本插件按“现状（As-is）”提供，仅针对特定版本，不保证与其他版本或其他插件的兼容性。不承诺持续维护或接受功能请求。MIT 协议允许你自行 fork 并修改。**

**一个适用于 Paper 26.3 和 Java 25 的服务器管理套件。** 包含秒杀剑、禁言系统、服务器暂停、资源包推送、玩家保护和离线玩家数据查询——通过 `config.yml` 和 `messages.yml` 配置。

项目地址：https://modrinth.com/plugin/thekill

## 功能

### 秒杀剑（`/thekill kill give`）
- 下界合金剑，名称为 **The Kill**，不可破坏，无需附魔。
- 左键通过插件逻辑击杀目标，而不是原版伤害。可穿墙、远程（射线检测最远 512 格），也可击杀创造 / 旁观玩家（先临时切换为生存模式，再 `setHealth(0)`）。
- 右键抬头暂停服务器；右键低头切换自身的实体高亮。
- 自定义击杀广播；拦截原版死亡消息，避免重复。
- 权限由 `allowed-players`、`only-players`、`force-mode` 和 `global-enabled` 控制。

### 踢人/封禁剑（`/thekill kickban give`）
- 钻石剑，不可破坏，黄色名称。
- 左键：使用自定义封禁界面永久封禁玩家，然后踢出。
- 右键：使用自定义踢出界面踢出玩家。
- 白名单：`kickban-players`。

### 禁言系统
- `/thekill speak mute|unmute|toggle|list`，以及 `/mute`、`/unmute`、`/mtoggle` 简化指令。
- 拦截聊天（`AsyncChatEvent`）和发言类指令（`/say`、`/me`、`/msg`、`/tell`、`/tellraw`、`/teammsg`、`/tm` 等）。
- 白名单：`speak-players`；禁言名单：`muted-players`。

### 服务器暂停 / 恢复
- 通过秒杀剑右键抬头触发，或在控制台执行 `/thekill server stop|start`。
- 冻结玩家移动、载具、生物、红石、活塞、火焰、生长、方块物理、聊天、指令、破坏/放置、交互、容器、丢弃、食用和换手。
- 命令方块无法执行指令（也完全不能执行 `/thekill`）。
- 修复人员不受限制；通过 `/thekill repair on|off|list` 管理，恢复时清空修复名单。

### 资源包 / 数据包推送（`/thekill package`）
- 可将 `plugins/TheKillPlugin/packages/` 下的任意 `.zip` 推送给单个玩家、选择器或全服。
- 模式：`now`（立即）、`join`（每次登录检查）、`nextjoin`（仅下一次登录推送一次）。
- `--must` 会在玩家拒绝或下载失败时将其踢出，原因为 `未接受服务器数据包或材质包`。
- 内置 HTTP 服务用于提供文件。`package-http-enabled` 默认为 **`false`**；使用前需设为 `true` 并将 `package-host` 设置为公网 IP 或域名。
- `/thekill package list` 显示每个包的推送状态，`now` 模式带时间戳。

### 实体高亮（`/thekill see`）
- 玩家可用 `/thekill see on|off|list`；控制台可用 `/thekill see forceon|forceoff|forcelist`。
- 使用每个玩家独立的计分板队伍 `thekill_glow` 和 `entity.setGlowing(true)`，每 20 tick 刷新。
- 控制台强制开启的高亮，玩家无法自行关闭。

### 命令方块管理（`/thekill cb`）
- `/thekill cb list` 扫描已加载区块，输出类型、环境、坐标、模式、条件状态、指令和上一个输出，并带可点击清除链接。
- `/thekill cb air` 清除所有已加载命令方块（仅控制台）。
- `/thekill cb allow add|del|list` 管理 CB 白名单（仅控制台）。

### 原版指令替换
- `ban`、`kick`、`ban-ip`、`tempban`、`tempban-ip` 由 `CommandInterceptor` 拦截，不在 `plugin.yml` 中声明。
- 通过 `config.yml` 的 `replacement-commands` 单独开关。
- `tempban` / `tempban-ip` 同时支持 `<player> <time>` 和 `<time> <player>` 两种顺序。
- 支持 `/tb` 和 `/tbi` 别名。
- IP 封禁支持 IPv4 和 IPv6。临时封禁在登录时显示总时长和剩余时长。

### 玩家保护（`/thekill protect`）
- `/thekill protect add|del|list`（仅控制台）。
- 被保护玩家不会被其他玩家的指令、近战攻击、生物索敌或右键交互针对。
- 控制台和被保护玩家本人不受限制。
- 命令方块中提及被保护玩家的指令会被取消。

### 离线玩家数据（`/thekill allplayerlist`）
- `/thekill allplayerlist` 列出所有曾加入过服务器的玩家。
- `/thekill allplayerlist <player|@selector>` 查询指定玩家。
- 显示 UUID、上次登录 IP、总游玩时长、上次登录时间、上次登录游玩时长和生效资源包。
- 输出**不包含** `| SERVER |` 前缀，方便复制。

## 环境要求

- **服务端：** Paper 26.3。Paper 26.3 目前仍为 alpha；生产使用前请先在测试服验证。
- **Java：** 25。
- **构建：** Maven，`mvn clean package`。

## 安装

1. 下载最新的 `TheKillPlugin-3.0.jar`。
2. 放入 `plugins/` 目录。
3. 启动服务器一次，生成 `config.yml` 和 `messages.yml`。
4. 编辑 `config.yml`：
   - 仅在需要使用资源包推送时，设置 `package-http-enabled: true`，并将 `package-host` 改为公网 IP 或域名。
   - 按需将玩家加入 `allowed-players`、`kickban-players`、`speak-players` 等白名单。
5. 重启服务器。

> `saveResource(..., false)` 不会覆盖已有文件。从旧版本升级时，请删除 `plugins/TheKillPlugin/config.yml` 和 `messages.yml` 以重新生成新键，或手动补齐缺失项。

## 指令

> 以下指令支持 Tab 补全：`/ban`、`/kick`、`/ban-ip`、`/tempban`、`/tempban-ip`、`/mute`、`/unmute`、`/mtoggle` 和 `/thekill package`。

### 秒杀剑 / 踢人封禁剑 / 禁言

- `/thekill kill give [player]` — 给予秒杀剑。需要秒杀剑白名单。
- `/thekill kickban give [player]` — 给予踢人/封禁剑。需要踢人剑白名单。
- `/thekill speak mute <player>` — 禁言指定玩家。需要禁言指令白名单。
- `/thekill speak unmute <player>` — 解除指定玩家禁言。需要禁言指令白名单。
- `/thekill speak toggle <player>` — 切换指定玩家禁言状态。需要禁言指令白名单。
- `/thekill speak list` — 查看被禁言玩家列表。需要禁言指令白名单。
- `/mute <player>` — 简化指令：禁言玩家。
- `/unmute <player>` — 简化指令：解除禁言。
- `/mtoggle <player>` — 简化指令：切换禁言状态。

### 其他管理

- `/thekill see on [player]` — 开启实体高亮（不填玩家则为自己）。需要秒杀剑白名单。
- `/thekill see off [player]` — 关闭实体高亮（不填玩家则为自己）。需要秒杀剑白名单。
- `/thekill see list` — 查看已开启实体高亮的玩家。需要秒杀剑白名单。
- `/thekill cb list` — 列出已加载的命令方块。需要秒杀剑白名单和 CB 白名单。

### 原版封禁 / 踢出指令

- `/ban <player> [原因]` — 永久封禁玩家。
- `/kick <player> [原因]` — 踢出玩家。
- `/ban-ip <player/IP> [原因]` — 封禁 IP（支持 IPv6）。
- `/tempban <player> <时长> [原因]` — 临时封禁玩家（例如 `10m`、`1h`、`1d`；别名 `/tb`）。
- `/tempban-ip <player/IP> <时长> [原因]` — 临时封禁 IP（例如 `10m`、`1h`、`1d`；别名 `/tbi`）。

### 控制台：秒杀剑高级管理

- `/thekill kill allow add <player>` — 添加玩家到秒杀剑白名单。
- `/thekill kill allow del <player>` — 从秒杀剑白名单移除玩家。
- `/thekill kill allow list` — 查看秒杀剑白名单。
- `/thekill kill global on` — 全局开启秒杀剑。
- `/thekill kill global off` — 全局关闭秒杀剑。
- `/thekill kill global allon` — 强制对所有白名单玩家开启。
- `/thekill kill global alloff` — 强制对所有白名单玩家关闭。
- `/thekill kill global true` — 解除强制模式。
- `/thekill kill only on <player>` — 仅对指定玩家单独启用秒杀剑。
- `/thekill kill only off <player>` — 取消指定玩家的单独启用。
- `/thekill kill only list` — 查看单独启用名单。
- `/thekill kickban allow add <player>` — 添加玩家到踢人/封禁剑白名单。
- `/thekill kickban allow del <player>` — 从踢人/封禁剑白名单移除玩家。
- `/thekill kickban allow list` — 查看踢人/封禁剑白名单。
- `/thekill speak allow add <player>` — 添加玩家到禁言指令白名单。
- `/thekill speak allow del <player>` — 从禁言指令白名单移除玩家。
- `/thekill speak allow list` — 查看禁言指令白名单。

### 控制台：服务器与命令方块

- `/thekill cb air` — 清除所有已加载的命令方块。
- `/thekill cb allow add <player>` — 添加玩家到 CB 白名单。
- `/thekill cb allow del <player>` — 从 CB 白名单移除玩家。
- `/thekill cb allow list` — 查看 CB 白名单。
- `/thekill server stop` — 暂停服务器。
- `/thekill server start` — 恢复服务器。
- `/thekill repair on <player>` — 批许玩家为修复人员。
- `/thekill repair off <player>` — 取消玩家的修复人员身份。
- `/thekill repair list` — 查看修复人员名单。

### 控制台：资源包推送

- `/thekill package <player|@selector|all> join <file> [--must]` — 每次登录检查/推送资源包。
- `/thekill package <player|@selector|all> now <file> [--must]` — 立即推送资源包。
- `/thekill package <player|@selector|all> nextjoin <file> [--must]` — 下次登录推送一次资源包。
- `/thekill package list` — 查看资源包列表与推送状态。

### 控制台：玩家保护

- `/thekill protect list` — 查看保护名单。
- `/thekill protect add <player>` — 添加玩家到保护名单。
- `/thekill protect del <player>` — 从保护名单移除玩家。

### 控制台：玩家数据查询

- `/thekill allplayerlist` — 查询所有曾加入过服务器的玩家数据。
- `/thekill allplayerlist <player|@selector>` — 查询指定玩家的数据。

### 控制台：实体高亮与系统

- `/thekill see forceon <player>` — 强制开启指定玩家的实体高亮。
- `/thekill see forceoff <player>` — 取消指定玩家的强制实体高亮。
- `/thekill see forcelist` — 查看强制高亮名单。
- `/thekill reload` — 重载配置文件。
- `/thekill unload` — 立即卸载插件。

更多详细信息可在游戏内使用 `/thekill help` 查看。

## 配置说明

- `server-prefix`、`server-pause-prefix`、`server-resume-prefix` 控制聊天前缀。
- 所有面向玩家的文本都位于 `messages.yml`（包括日志和帮助行），Java 中没有硬编码中文字符串。
- `protected-players` 通过字符串匹配命令参数进行判断。复杂的嵌套 `/execute` 或重定向 `/sudo` 指令可能需要额外测试。
- `package-http-enabled` 默认为 `false`。在启用并重启服务器前，资源包推送会返回明确的提示。
- `package-host` 默认为 `127.0.0.1`。向真实玩家推送资源包前，请改为公网 IP 或域名。

## 简要说明

TheKillPlugin 是一个适用于 Paper 26.3 / Java 25 的服务器管理套件。它提供由插件逻辑驱动的秒杀剑（绕过原版伤害）、同时拦截 `/say` 和 `/msg` 的禁言系统、冻结移动/红石/命令方块的全局服务器暂停、支持强制接受的资源包推送系统、每玩家独立的实体高亮、命令方块扫描与清除、封禁/踢出类原版指令替换、玩家保护以及离线玩家数据查询。所有文本均可在 `messages.yml` 中配置。资源包 HTTP 服务默认关闭，需在 `config.yml` 中启用并设置公网地址。插件当前为正式版本，但推荐先在测试服验证。

-----
# English version


# TheKillPlugin

***If you need to contact the developer, you can email 'Thekill.Plugin@outlook.com'***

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

> Tab completion is available for `/ban`, `/kick`, `/ban-ip`, `/tempban`, `/tempban-ip`, `/mute`, `/unmute`, `/mtoggle`, and `/thekill package`.

### Kill Sword / Kick-Ban Sword / Mute

- `/thekill kill give [player]` — Give the Kill Sword. Requires Kill whitelist.
- `/thekill kickban give [player]` — Give the Kick/Ban Sword. Requires Kick/Ban whitelist.
- `/thekill speak mute <player>` — Mute the specified player. Requires Speak whitelist.
- `/thekill speak unmute <player>` — Unmute the specified player. Requires Speak whitelist.
- `/thekill speak toggle <player>` — Toggle mute status of the specified player. Requires Speak whitelist.
- `/thekill speak list` — View the muted player list. Requires Speak whitelist.
- `/mute <player>` — Shortcut: mute a player.
- `/unmute <player>` — Shortcut: unmute a player.
- `/mtoggle <player>` — Shortcut: toggle mute status.

### Other Management

- `/thekill see on [player]` — Enable entity glow (targets yourself if `player` is omitted). Requires Kill whitelist.
- `/thekill see off [player]` — Disable entity glow (targets yourself if `player` is omitted). Requires Kill whitelist.
- `/thekill see list` — View players with entity glow enabled. Requires Kill whitelist.
- `/thekill cb list` — List loaded command blocks. Requires both Kill whitelist and CB whitelist.

### Vanilla Ban / Kick Commands

- `/ban <player> [reason]` — Permanently ban a player.
- `/kick <player> [reason]` — Kick a player.
- `/ban-ip <player/IP> [reason]` — Ban an IP (supports IPv6).
- `/tempban <player> <duration> [reason]` — Temporarily ban a player (e.g. `10m`, `1h`, `1d`; alias `/tb`).
- `/tempban-ip <player/IP> <duration> [reason]` — Temporarily ban an IP (e.g. `10m`, `1h`, `1d`; alias `/tbi`).

### Console: Kill Sword Advanced Management

- `/thekill kill allow add <player>` — Add a player to the Kill Sword whitelist.
- `/thekill kill allow del <player>` — Remove a player from the Kill Sword whitelist.
- `/thekill kill allow list` — View the Kill Sword whitelist.
- `/thekill kill global on` — Enable the Kill Sword globally.
- `/thekill kill global off` — Disable the Kill Sword globally.
- `/thekill kill global allon` — Force enable for all whitelisted players.
- `/thekill kill global alloff` — Force disable for all whitelisted players.
- `/thekill kill global true` — Clear force mode.
- `/thekill kill only on <player>` — Enable the Kill Sword only for the specified player.
- `/thekill kill only off <player>` — Disable solo enable for the specified player.
- `/thekill kill only list` — View the solo-enabled player list.
- `/thekill kickban allow add <player>` — Add a player to the Kick/Ban Sword whitelist.
- `/thekill kickban allow del <player>` — Remove a player from the Kick/Ban Sword whitelist.
- `/thekill kickban allow list` — View the Kick/Ban Sword whitelist.
- `/thekill speak allow add <player>` — Add a player to the Mute Command whitelist.
- `/thekill speak allow del <player>` — Remove a player from the Mute Command whitelist.
- `/thekill speak allow list` — View the Mute Command whitelist.

### Console: Server & Command Blocks

- `/thekill cb air` — Remove all loaded command blocks.
- `/thekill cb allow add <player>` — Add a player to the CB whitelist.
- `/thekill cb allow del <player>` — Remove a player from the CB whitelist.
- `/thekill cb allow list` — View the CB whitelist.
- `/thekill server stop` — Pause the server.
- `/thekill server start` — Resume the server.
- `/thekill repair on <player>` — Authorize a player as a repair player.
- `/thekill repair off <player>` — Remove a player's repair player status.
- `/thekill repair list` — View the repair player list.

### Console: Resource Pack Push

- `/thekill package <player|@selector|all> join <file> [--must]` — Check/push the pack on every login.
- `/thekill package <player|@selector|all> now <file> [--must]` — Push the pack immediately.
- `/thekill package <player|@selector|all> nextjoin <file> [--must]` — Push the pack once on next login.
- `/thekill package list` — View pack list and push status.

### Console: Player Protection

- `/thekill protect list` — View protected players.
- `/thekill protect add <player>` — Add a player to the protection list.
- `/thekill protect del <player>` — Remove a player from the protection list.

### Console: Player Data Lookup

- `/thekill allplayerlist` — Query data for all players who have joined the server.
- `/thekill allplayerlist <player|@selector>` — Query data for the specified player.

### Console: Entity Glow & System

- `/thekill see forceon <player>` — Force-enable entity glow for the specified player.
- `/thekill see forceoff <player>` — Remove forced entity glow from the specified player.
- `/thekill see forcelist` — View the forced glow player list.
- `/thekill reload` — Reload configuration.
- `/thekill unload` — Unload the plugin immediately.

You can check the details in the game's help subcommand.

## Configuration Notes

- `server-prefix`, `server-pause-prefix`, `server-resume-prefix` control the chat prefix.
- All player-facing text lives in `messages.yml` (including logs and help lines). No Chinese strings are hardcoded in Java.
- `protected-players` is checked by string-matching command arguments. Complex nested `/execute` or redirecting `/sudo` commands may need additional testing.
- `package-http-enabled: false` by default. Resource pack push returns a clear message until you enable it and restart.
- `package-host` defaults to `127.0.0.1`. Change it to your public IP or domain before pushing packs to real players.

## Short English Summary

TheKillPlugin is a Paper 26.3 / Java 25 server management suite. It provides a plugin-driven Kill Sword that bypasses vanilla damage, a mute system that also blocks `/say` and `/msg`, a global server pause that freezes movement, redstone, and command blocks, a resource pack push system with optional forced acceptance, per-player entity glow, command block scanning and clearing, vanilla command replacement for bans and kicks, player protection, and offline player data lookup. All text is configurable in `messages.yml`. Resource pack HTTP serving is disabled by default and must be enabled in `config.yml` along with a public host address. The plugin is currently the official version, but it's recommended to test it on the test server first.
