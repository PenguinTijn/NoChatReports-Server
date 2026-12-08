# NoChatReports-Server

> [!IMPORTANT]
> This project is an independent, community plugin and is **not affiliated with,
> endorsed by, or connected to** [No-Chat-Reports](https://github.com/Aizistral-Studios/No-Chat-Reports)
> by Aizistral-Studios in any way. The similarity in names is deliberate but
> descriptive: this plugin family is made *for* servers whose players happen to
> use that client mod — it is not the mod itself, it is not built from its source
> code, and it makes no claim on its behalf. All rights and credit for the
> No-Chat-Reports mod belong to Aizistral-Studios; the "safe server" contract this
> plugin implements is publicly documented by that project, which is why it is
> implemented here.

Server and proxy plugins that keep player chat out of the vanilla **chat
reporting** pipeline (Minecraft 1.19.1 up to the current 26.x releases) and get
servers recognized as **Safe** by the [No-Chat-Reports](https://modrinth.com/mod/no-chat-reports)
client mod.

One build produces three drop-in jars:

| Jar | Install on | Java |
|---|---|---|
| `server/build/libs/NoChatReports-Bukkit-0.1.0.jar` | Bukkit, Spigot, Paper, Purpur, Folia | 25+ (runtime) |
| `bungeecord/build/libs/NoChatReports-Bungee-0.1.0.jar` | BungeeCord, Waterfall | 21+ (runtime) |
| `velocity/build/libs/NoChatReports-Velocity-0.1.0.jar` | Velocity **4.0+** (tested 4.0.0, 4.1.1, 4.2.0, 4.3.0, 4.3.1) | 25+ (runtime) |

Only **one side** is required: running it on the backend server is enough; running
it on a proxy is enough even for vanilla backends. Running it on both is fully
supported and idempotent.

## How it works

The plugins implement the three requirements from the No-Chat-Reports wiki page
[How to Get Safe Server Status](https://github.com/Aizistral-Studios/No-Chat-Reports/wiki/How-to-Get-Safe-Server-Status):

### 1. Chat signature stripping
Signed player messages (`Player Chat Message` packets, MC 1.19.1+) are cancelled
before relay and re-sent as unsigned **system chat** with the same rendered
content (server-side modified renderings are preferred when a plugin reformatted
the message, otherwise the formatted plain content is used). The player chat
*header* packets used on 1.19.1/1.19.2 are dropped as well.

For No-Chat-Reports clients this is the gold-standard behavior (the same result
as the FreedomChat plugin or the No-Chat-Reports server mod): recipients only
ever hold unsigned system messages, which cannot be packaged into a report
against any player.

On servers older than 1.19.1 (no signing exists) the listeners are silent no-ops.

### 2. Safe-server status ping
Every outgoing server-list ping response gains `"preventsChatReports": true`
(and `"enforcesSecureChat": false`, kept consistent with the login packet
rewrite). The No-Chat-Reports client then shows the **Safe Server icon** in the
multiplayer menu and a **Secure** status in the chat screen.

Because this is done at the packet level, it applies no matter whether the ping
is answered by the backend server, by the proxy itself, or passed through from
the backend.

### 3. `enforce-secure-profile` suppression
The `enforcesSecureChat` flag of the login (join game) packet is rewritten to
`false` on all platforms, so clients are never required to send signed
messages and No-Chat-Reports never flags the server as *Unsafe*.

The **server** jar additionally patches `server.properties`
(`enforce-secure-profile=false`, with a one-time backup saved as
`server.properties.ncr-backup`) and tries to flip the flag of the running
instance via reflection, so vanilla stops kicking clients without profile keys
(offline mode, Geyser, etc.) even before a restart.

## Install

1. Build (or download) the jar for your platform — see [Building](#building).
2. Drop a single jar into your platform's plugin folder
   (`plugins/` for Bukkit forks and BungeeCord/Waterfall, `plugins/` for Velocity).
3. Restart. A default `plugins/NoChatReports/config.yml` is created on first run.

Run the same jar family on both the proxy and the backend — all listeners are
idempotent (ping keys are only added when missing/changing, chat already arrives
unsigned is passed through untouched).

> **Note:** the jar ships its own (relocated) copy of PacketEvents, gson and
> adventure. Do not expect it to coexist with a separately installed
> PacketEvents on the same connection — install either the PacketEvents plugin
> or this plugin, not both.

## Configuration (`plugins/NoChatReports/config.yml`)

| Option | Default | Effect |
|---|---|---|
| `safe-server-ping` | `true` | Adds `preventsChatReports` to the server list ping. |
| `strip-chat-signatures` | `true` | Relays signed player chat as unsigned system chat (drops headers). |
| `suppress-secure-profile` | `true` | Rewrites the login packet's `enforcesSecureChat` to `false`. |
| `fix-server-properties` | `true` | *(server jar only)* patches `enforce-secure-profile=false` into `server.properties` + live reflection fix. |
| `verbose` | `false` | Logs every stripped message and patched ping. |

All options are booleans; unknown entries are ignored with a warning.

## Commands

| Command | Platforms | Description |
|---|---|---|
| `/ncr status` | server (Bukkit) | Shows each protection state and the packet engine status. |
| `/ncr reload` | server (Bukkit) | Re-reads `config.yml` live; listeners pick it up immediately. |
| `/ncrp status` | proxies (Bungee/Velocity) | Same output, from the proxy. |
| `/ncrp reload` | proxies (Bungee/Velocity) | Re-reads `plugins/NoChatReports/config.yml` from the proxy. |

The proxy command is deliberately named `ncrp`: a command registered on the
proxy shadows same-named backend commands, so the distinct name lets both
editions be used at once when the plugin is installed on the proxy **and** the
backend server.

*(The server command requires the `nochatreports.admin` permission, default: operators. `status` prints one compact line (green `on` / red `OFF` per feature, deviations listed separately) plus a clickable author line linking to [github.com/PenguinTijn](https://github.com/PenguinTijn).)*

## Verifying

See [VERIFY.md](VERIFY.md) for a manual smoke checklist, including how to read
the raw ping JSON and what a No-Chat-Reports client should display.

## Building

```bash
./gradlew build
```

Outputs:

* `server/build/libs/NoChatReports-Bukkit-<version>.jar`
* `bungeecord/build/libs/NoChatReports-Bungee-<version>.jar`
* `velocity/build/libs/NoChatReports-Velocity-<version>.jar`

Toolchain: Java 25 (Gradle 9.9, foojay auto-provisions). The Bungee jar is
compiled with Java 21 semantics; the server and velocity jars target Java 25
because the current platform APIs require it.

PacketEvents is resolved from `repo.codemc.io`, Paper/Velocity artifacts from
`repo.papermc.io`, everything else from Maven Central.

## Project layout

```
common/                platform-independent listeners + config (PacketEvents API)
  listener/SafePingListener        preventsChatReports ping patch
  listener/SignatureStripListener  player chat -> unsigned system chat, header drop
  listener/SecureProfileListener   enforcesSecureChat -> false on the login packet
server/                Bukkit plugin (+ server.properties fix, /ncr command)
bungeecord/            BungeeCord/Waterfall plugin (/ncrp command)
velocity/              Velocity plugin (/ncrp command, reflective Adventure bridge)
```

## Notes and limitations

* Message **formatting is preserved** up to what the packet carries. On
  1.19.3+ the rendering comes from the chat-type templates the server sends in
  its registry data; PacketEvents rebuilds it, so custom chat-type templates
  from the backend are honored.
* On 1.19.1/1.19.2 suppressed messages are not acknowledged client-side; the
  vanilla server tolerates this (same as FreedomChat), but treat that era as
  the least-tested one.
* `/me`, `/say`, `/tell` and similar commands were never signed per-recipient;
  they arrive as system/disguised chat and are simply passed through.
* The ping patch is additive and idempotent: keys are only added or corrected,
  never removed, and other plugins' ping modifications survive.

## License

This project is licensed under the **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International**
license (`CC BY-NC-SA 4.0`) — Copyright © 2026 PenguinTijn. See [`LICENSE`](LICENSE) for the full legal text
and the [license deed](https://creativecommons.org/licenses/by-nc-sa/4.0/) for a human-readable summary:
you may use, share and adapt this software with attribution, for **non-commercial** purposes, distributing
adaptations under the same license.

This license covers this project's source code and documentation only. The bundled third-party code keeps
its own license; in particular the relocated PacketEvents copy remains under its original upstream terms,
and the No-Chat-Reports docs referenced throughout this file belong to their authors.

## Credits

* [No-Chat-Reports](https://github.com/Aizistral-Studios/No-Chat-Reports) by
  Aizistral — the mod whose "safe server" contract this plugin implements, and
  its wiki for the reference material.
* [FreedomChat](https://github.com/ocelotpotpie/FreedomChat) — reference
  implementation of the outgoing packet rewrite.
* [AL1L's BungeeCord example](https://github.com/Aizistral-Studios/No-Chat-Reports/discussions/206)
  — reference for the proxy ping patch.
* [PacketEvents](https://github.com/retrooper/packetevents) — the packet API
  that makes a single codebase work across all platforms and versions.
