# NoChatReports-Server

<a href="https://www.curseforge.com/minecraft/bukkit-plugins/nochatreports-server"><img alt="curseforge" height="28" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/available/curseforge_vector.svg"></a> <a href="https://modrinth.com/plugin/nochatreports-server"><img alt="modrinth" height="28" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/available/modrinth_vector.svg"></a> <a href="https://hangar.papermc.io/PenguinTijn/NoChatReports-Server"><img alt="hangar" height="28" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/available/hangar_vector.svg"></a> <a href="https://github.com/PenguinTijn/NoChatReports-Server"><img alt="github" height="28" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/available/github_vector.svg"></a> <a href="https://codeberg.org/PenguinTijn/NoChatReports-Server"><img alt="codeberg" height="28" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/available/codeberg_vector.svg"></a>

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

A server and proxy plugin that prevents chat reporting
by removing chat signatures (implemented in Minecraft 1.19.1 and up).

A **single universal jar** supports all platforms: **Bukkit, Spigot, Paper, Purpur,
Folia (servers), BungeeCord, Waterfall and Velocity (proxies)**. It carries every
platform descriptor internally — drop the same file on whichever side of your network
needs it.

Servers using this plugin will also be recognized as **Safe** by the [No-Chat-Reports](https://github.com/Aizistral-Studios/No-Chat-Reports)
client mod.

This plugin is only required on **one side**. Running it on the backend server(s) when using a proxy is completely optional. Note that running this plugin on the backend server(s) only works, but wont mark your server as **Safe** in client mod.

## Configuration (`plugins/NoChatReports/config.yml`)

| Option | Default | Effect |
|---|---|---|
| `safe-server-ping` | `true` | Adds `preventsChatReports` to the server list ping. |
| `strip-chat-signatures` | `true` | Relays signed player chat as unsigned system chat (drops headers, re-applies chat decoration so sender names survive the conversion). |
| `suppress-secure-profile` | `true` | Rewrites the login packet's `enforcesSecureChat` to `false`. |
| `suppress-verification-toast` | `false` | Prevents vanilla clients' "Chat messages can't be verified" toast (join packet reports `enforcesSecureChat=true`). No-Chat-Reports clients keep showing a Safe/Secure status (verified in practice). Takes precedence over `suppress-secure-profile`. |
| `fix-server-properties` | `true` | *(server jar only)* patches `enforce-secure-profile=false` into `server.properties` + live reflection fix. |
| `verbose` | `false` | Logs every stripped message and patched ping. |

All options are booleans; unknown entries are ignored with a warning.

## Commands

| Command | Description |
|---|---|
| `/ncr status` | Shows each protection state and the packet engine status. |
| `/ncr reload` | Re-reads `config.yml` live; listeners pick it up immediately. |

For the proxy version the command is renamed to `ncrp` so both
commands be used when the plugin is installed on the proxy **and** the backend server(s).

The server command requires the `nochatreports.admin` permission and can be used by operators by default.

## Development
Everything needed to work on this project lives in [DEVELOPMENT.md](DEVELOPMENT.md) —
from setting up a build environment and running the test suite to the architecture
behind the plugins, the compatibility expectations, and how new releases are
built, published and deployed.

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
