# Verification checklist

Manual smoke checklist for the NoChatReports plugins. Work through it after
installing on an actual test server; nothing here can be fully automated from
the build alone because it depends on a running server, real clients and the
No-Chat-Reports mod.

## 0. Build artifacts

```bash
./gradlew clean build
```

Expect `BUILD SUCCESSFUL` with all unit tests green, and this single deliverable:

* `universal/build/libs/NoChatReports-<version>.jar` — installs on **every** supported
  platform (it carries all three platform descriptors: `plugin.yml`, `bungee.yml`,
  `velocity-plugin.json`). The per-module jars under `*/build/libs/` are internal
  intermediates, not for installation.

The universal jar was boot-smoked (real headless boots) on Velocity 4.3.1,
BungeeCord 26.1-R0.1 and Paper 26.4: plugin load, PacketEvents injection, active
protections and `/ncr`/`/ncrp` feedback verified on each.

Heads-up: re-running the release job for an *already-published* tag fails at the
asset-overwrite step (Gitea quirk) — the release itself is published correctly at
that point; prefer a new version tag over re-running an old one.

## 1. Server list ping (`preventsChatReports`)

Raw check with [mcstatus](https://github.com/dinnerbone/mcstatus):

```bash
python3 -m pipx install mcstatus
python3 - <<'EOF'
from mcstatus import JavaServer
raw = JavaServer.lookup("127.0.0.1:25565").status().raw
print(raw)
assert raw.get("preventsChatReports") is True, "preventsChatReports missing!"
assert raw.get("enforcesSecureChat", False) is False, "enforcesSecureChat is true!"
print("PING OK: preventsChatReports set, enforcement off")
EOF
```

The raw JSON must contain `"preventsChatReports": true`. Also confirm:

* [ ] `"enforcesSecureChat"` is `false` if present.
* [ ] The MOTD, favicon, player count etc. are unchanged from before installing.
* [ ] Same result when pinging **through the proxy** (Velocity/Bungee answer their
      own pings) and with Bungee `ping-passthrough: all`.

## 2. Chat signatures are stripped

1. Join with two vanilla clients (or one vanilla + one NCR client) on a server
   **without** ViaVersion translation ambiguity (same version on both sides).
2. [ ] Have client A send a chat message.
3. [ ] Client B sees the message normally, with formatting — and above all the
       sender name (`<Name>` prefix) — intact. On 1.19.3+ the relay re-applies
       chat decoration server-side (the packet alone carries undecorated text);
       a regression there hides every player's name in chat.
4. [ ] Server log with `verbose: true` shows `Relayed player chat as an unsigned
       system message`.
5. [ ] With the No-Chat-Reports **client** installed: hovering the message shows
       **no** report ability / no signature indicator — the message is a system
       message.
6. [ ] On a 1.19.1/1.19.2 protocol client additionally confirm no duplicate
       header side-effects (headers arrive as separate packets; with the plugin
       installed they must be dropped — messages should never fail to appear).

## 3. No-Chat-Reports client status

With the [No-Chat-Reports](https://modrinth.com/mod/no-chat-reports) client mod
installed (any version that supports `preventsChatReports`, 1.19.2-v1.11.0+):

* [ ] The server shows the **Safe Server icon** in the multiplayer menu.
* [ ] The chat screen shows **Secure** as the server status.
* [ ] No "server demands signed messages" / *Unsafe* warning appears on join.

*Note: with the server config option `suppress-verification-toast: true` the vanilla
"Chat messages can't be verified" join toast is gone; verified in practice that this
does **not** affect the checks above — the NCR client keeps showing Safe/Secure.*

## 4. `enforce-secure-profile` (server jar)

* [ ] After starting the server once, `server.properties` contains
      `enforce-secure-profile=false` (only if `fix-server-properties: true`).
* [ ] A `server.properties.ncr-backup` exists with the original content.
* [ ] A second start does not rewrite the file again (idempotent) and the
      backup is not clobbered.
* [ ] With the option enabled in `server.properties`, an offline-mode (or
      Geyser) client can join without the "You must sign the chat conversation"
      kick.

## 5. Proxies

* **Velocity:** `/ncrp status` prints per-protection state; `/ncrp reload`
  re-reads `plugins/NoChatReports/config.yml`. Both work from console and from
  an in-game player.
* **Bungee:** same commands; confirm `bungee.yml` is what BungeeCord loaded
  (`/glist` shows the plugin as `NoChatReports-Bungee`).
* [ ] `/ncrp` on the proxy and `/ncr` on the backend both
      respond when the plugin is installed on both sides — the proxy never
      swallows the backend command.
* [ ] Chat through proxy → backend arrives **unsigned** (check with the NCR
      client as in step 2).
* [ ] Pong: proxy pings show `preventsChatReports` (step 1) even though the
      backend never sent it (vanilla backend, only proxy plugin installed).

## 6. Config and degraded mode

* [ ] Set every option to `false`, `/ncr reload` → status reflects all-off;
      signed chat relay returns.
* [ ] Corrupt `config.yml` (e.g. `verbose: maybe`) → server still starts, a
      warning is logged, the default is used.
* [ ] Delete PacketEvents' jar (or otherwise break its data folder) → the
      plugin logs a *degraded* warning instead of crashing the server, and
      `/ncr status` shows `unavailable (degraded mode)`.
