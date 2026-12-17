# DEVELOPMENT

Developer documentation for the NoChatReports plugin family: project structure,
building, testing, architecture constraints, and the FlareNet deployment flow.

## Project structure

```
NoChatReports-Server/
├─ common/       platform-independent core — built against the PacketEvents 2.x API only
│   ├─ listener/SafePingListener        adds preventsChatReports (+ enforcesSecureChat) to pings
│   ├─ listener/SignatureStripListener  signed player chat → unsigned system chat; drops 1.19.x headers
│   ├─ listener/ChatDecoration          re-applies 1.19.3+ chat decoration (sender names) server-side
│   ├─ listener/SecureProfileListener   rewrites enforcesSecureChat=false on the join game packet
│   ├─ StatusJsonPatcher                raw ping JSON mutation (tested)
│   ├─ MiniConfig / ConfigUtil          flat YAML-ish config parser (tested)
│   └─ NcrLog / NoChatReportsCommon     logging abstraction + shared listener bootstrap
├─ server/       Bukkit plugin (Bukkit/Spigot/Paper/Purpur/Folia)
│   ├─ ServerPropertiesFix              enforce-secure-profile file patch (tested) + live reflection
│   ├─ command/NcrCommand               /ncr status|reload (BungeeCord chat components)
│   └─ NoChatReportsPlugin              PacketEvents bootstrap + degraded-mode guards
├─ bungeecord/   BungeeCord/Waterfall proxy plugin (/ncrp)
├─ velocity/     Velocity proxy plugin (/ncrp, reflective adventure bridge)
├─ universal/    assembles the single deliverable jar (merges the three platform jars)
└─ .github/workflows/build.yml         CI (Gitea-compatible): build + artifacts + releases
```

Artifacts:

- **Deliverable:** `universal/build/libs/NoChatReports-<version>.jar` — one jar that
  installs on every supported platform. Assembled by merging the three platform shadow
  jars: each carries its own platform descriptor (`plugin.yml` / `bungee.yml` /
  `velocity-plugin.json`), its platform main class, and its PacketEvents flavor
  relocated into a distinct namespace (`…shaded.pe.impl.spigot` / `…bungee` /
  `…velocity`) while the PacketEvents API, gson and kyori namespaces are shared and
  identical (the merge only dedupes identical content). Hosts lazy-load only their own
  descriptor's classes.
- **Intermediates (not released):** `server/build/libs/NoChatReports-Bukkit-<version>.jar`,
  `bungeecord/build/libs/NoChatReports-Bungee-<version>.jar`,
  `velocity/build/libs/NoChatReports-Velocity-<version>.jar`.

## Prerequisites

- JDK 25 to run Gradle and compile (Gradle 9.9 wrapper + `foojay-resolver-convention`
  auto-provisions the toolchain on first build; a system JDK 17+ is enough to start Gradle).
- Network access to three repositories:
  - Maven Central (junit, gson, kyori, bungeecord-api)
  - `https://repo.papermc.io/repository/maven-public/` (paper-api, velocity-api)
  - `https://repo.codemc.io/repository/maven-releases/` (PacketEvents)
- On hosts with no local JDK 25, the foojay resolver downloads one into `~/.gradle/jdks`.

## Building

```bash
./gradlew --console=plain build          # everything: compile + test + shadowed jars
./gradlew --console=plain :velocity:build # a single module
./gradlew --console=plain clean build    # from scratch
```

Compile targets:

| Module | Bytecode | Why |
|---|---|---|
| `common` | Java 21 (`options.release = 21`) | shared across the platform jars |
| `bungeecord` | Java 21 | internal intermediate only — the universal jar ships Java 25 bytecode |

The universal deliverable therefore requires **Java 25 on every host, including
BungeeCord/Waterfall** (the per-Bungee-Java 21 floor only applies to the internal
intermediate).
| `server` | Java 25 | `paper-api 26.3` declares a Java 25 runtime |
| `velocity` | Java 25 | `velocity-api 4.3.1` declares a Java 25 runtime |

## Shading & relocation (read this before touching the velocity module)

Each platform jar shades its PacketEvents build plus the libraries PacketEvents needs
at runtime but hosts may not provide in a matching version:

| Relocation | Destination |
|---|---|
| `com.github.retrooper.packetevents` | `nl.penguintijn.nochatreports.shaded.packetevents` |
| `io.github.retrooper.packetevents` | `nl.penguintijn.nochatreports.shaded.pe.impl.<platform>` — **distinct per module**: `.spigot` (server), `.bungee` (bungeecord), `.velocity` (velocity) |
| `net.kyori` (adventure + examination) | `nl.penguintijn.nochatreports.shaded.kyori` |
| `com.google.gson` | `nl.penguintijn.nochatreports.shaded.gson` |

Rules enforced by build and tests:

- **Never write a literal `net.kyori…` string** in velocity (or any shaded) sources.
  The shadow relocator rewrites string constants in class files — *including bare
  `net.kyori` fragments* — so host class names are always assembled at runtime from
  pieces split between `net.` and `kyori.` (see `VelocityNcrCommand`), and
  `java.util.String.join` is used because javac does not fold that call into a single
  constant. `HostCommandNamesTest` scans the compiled class to enforce this.
- The relocation scope must never include the host-provided types we compile against
  (`org.bukkit.*`, `net.md_5.*`, `com.velocitypowered.*`, `io.netty.*`).

## Testing

```bash
./gradlew --console=plain test
```

28 JUnit tests; all logic that does not need a live server:

- `StatusJsonPatcherTest` — ping JSON mutation, idempotency, malformed-input passthrough
- `MiniConfigTest`, `ConfigUtilTest` — flat config parsing, default handling, tolerance
- `ChatDecorationTest` — 1.19.3+ chat decoration replication (vanilla registry id →
  decorated type, `<name> message` rendering, literal and bare-content fallbacks);
  also proves PacketEvents' bundled registry resolves chat types by vanilla wire id
- `ServerPropertiesFixTest` — `server.properties` patch + one-time backup
- `HostCommandNamesTest` — velocity host-FQCN assembly + compiled-class relocation scan
  + the immutable adventure copy contract

PacketEvents itself is intentionally not mocked; the listeners are exercised on real
platforms (see "Local Velocity test rig" and `VERIFY.md`).

## Architecture constraints (learned the hard way)

1. **Adventure components are immutable.** `color()`, `clickEvent()`, `hoverEvent()`
   return *copies*; calling them as statements silently discards the styling. The
   reflective bridge (`VelocityNcrCommand.HostMessages`) returns the styled copy and
   every call site reassigns — keep it that way (`HostCommandNamesTest` partially
   guards this, and the in-pod verifier below proves it fully).
2. **Chat-component bridge failures must not be silent.** The first bridge failure is
   logged (`Chat component bridge failed …`); resist the urge to swallow more.
3. **Listener idempotency:** the ping patch only adds/corrects keys, chat that already
   reaches the host as unsigned passes through — running the plugin on the proxy *and*
   the backend is safe.
4. **Degraded mode:** every PacketEvents bootstrap step is guarded; if it fails the
   plugin logs a warning and continues with the non-packet features (e.g. the
   `server.properties` fix on Bukkit).
5. **API drift notes (adventure 5.2 host):** use `ClickEvent.openUrl(String)` (the
   4.x `clickEvent(Action, String)` factory is gone), and `HoverEventSource` now lives
   in `net.kyori.adventure.text.event`.

## Version support

| Jar | Platforms | Host Java | MC versions (protections active) |
|---|---|---|---|
| Bukkit | Bukkit/Spigot/Paper/Purpur/Folia | 25+ | 1.19.1 → 26.3+ |
| Bungee | BungeeCord, Waterfall | 21+ | 1.19.1 → 26.3+ |
| Velocity | Velocity 4.0+ (tested 4.0.0–4.3.1) | 25+ | 1.19.1 → 26.3+ |

- Below 1.19.1 the jars still load but the protections are no-ops (no signatures exist).
- 1.19.1/1.19.2 are the least-tested era: chat headers are dropped and unacknowledged
  last-seen messages are tolerated (FreedomChat approach).
- The live `enforceSecureProfile` reflection is best-effort (needs a Mojang-mapped
  runtime); the `server.properties` patch is the durable guarantee.

## Local Velocity test rig

The Velocity version line was boot-tested locally; repeat with:

```bash
cd /tmp/velocity-tests && mkdir -p v<N>/{plugins}
# download a build for the version under test:
curl -sm 30 "https://fill.papermc.io/v3/projects/velocity/versions/4.1.1/builds/latest" \
  | jq -r '.downloads["server:default"].url' | xargs curl -sm 120 -o velocity-4.1.1.jar
cp NoChatReports-Velocity-<version>.jar v411/plugins/
cd v411
( sleep 11;      printf 'ncrp status\n';  sleep 2;
  printf 'ncrp reload\n'; sleep 2; printf 'shutdown\n' ) |
timeout 75 <path-to>/jdk25/bin/java -jar ../velocity-4.1.1.jar 2>&1 |
grep -aiE 'nochat|packetevents|reloaded|exception'
```

JDK 25 is required (the 4.x jars are class-file v69 — Java 17 refuses them). A quick
Adoptium fetch works: `api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse`.

## CI & releases

`.github/workflows/build.yml` runs on Gitea Actions as well:

- `push` (branch `main`, tags `v*`), `pull_request` against `main`, and manual dispatch.
- Build job: JDK 25 (`actions/setup-java`), Gradle setup with wrapper validation + caching,
  `./gradlew build`, then one **flat** artifact `NoChatReports-jars` (guard: fails if fewer
  than 3 jars are staged — Gitea's artifact API keeps per-artifact subdirectories, so a
  single flat artifact is used deliberately).
- Release job (only `v*` tags): asserts the tag equals the Gradle `version` from the root
  `build.gradle.kts`, downloads the artifact and publishes a release with auto notes.
- **Mirror releases**: separate jobs publish to **GitHub** and **Codeberg** whenever
  the mirror tokens exist (`MIRROR_GITHUB_TOKEN` / `MIRROR_CODEBERG_TOKEN` secrets; the
  jobs skip themselves while they don't), assuming the same `owner/name` as this
  repository on those hosts
  ([`.github/scripts/publish-mirror-release.sh`](.github/scripts/publish-mirror-release.sh);
  their APIs mirror the release shape, GitHub asset uploads go to `uploads.github.com`).
  They reuse the version the build job determined — a mismatched tag never reaches the
  mirrors — and the release title is the tag itself (`vX.Y.Z`). Failed mirror uploads
  fail their own job loudly; mirror releases carry a `Mirrored from the primary
  release…` link instead of full notes — the Gitea release stays the source of truth.
- **Verification-toast suppression** (`suppress-verification-toast: true`) flips the
  join packet's `enforcesSecureChat` to `true` so vanilla clients stop showing the
  "Chat messages can't be verified" toast; it takes precedence over
  `suppress-secure-profile`, and No-Chat-Reports clients keep reporting the server as
  Safe/Secure (verified in-game) — no per-host configuration change needed.

Release procedure:

1. Bump `version = "<new>"` in the root `build.gradle.kts`; commit.
2. Tag `v<new>` (the CI guard fails on mismatch) and push the tag.
3. Check the Actions run — the release should contain all three jars.
4. Copy the new jars into `/mnt/flarenet-template` (see below) and restart the services.

## Store publishing (MCReleaser)

Tag pushes (`v*`) and manual dispatches run `.github/workflows/publish.yml`, which is
split into independent jobs so each store publishes (and fails) on its own:

- **`build`** — compiles and uploads the universal jar as a CI artifact named
  `NoChatReports-jars`, and publishes the release `version` as a job output
  (tag → strip `v`; manual dispatch → the Gradle `version`).
- **`modrinth`** / **`hangar-paper`** / **`hangar-velocity`** / **`hangar-waterfall`** /
  **`curseforge`** — each `needs: build`, downloads the artifact from `dist/` and
  publishes with [MCReleaser](https://github.com/HSGamer/MCReleaser). They skip when
  their variable is unset, so unconfigured stores never run — and a failing store
  only turns its own job red instead of affecting the others.

All store identifiers are driven by repository **variables** (`vars.*`, Gitea:
*Settings → Actions → Variables*). `MOD_LOADERS` is the master switch that gates the
Modrinth/CurseForge jobs **and** the Hangar platforms.

| Variable | Used by | Notes |
|---|---|---|
| `GAME_VERSIONS` | all stores | Space-separated MC versions the artifacts support; keep it current with each MC drop. |
| `MOD_LOADERS` | all stores | **Space-separated** loader slugs (e.g. `paper spigot purpur folia bukkit bungeecord velocity`). Drives the Modrinth loader list, the CurseForge mod loaders, and gates the Hangar steps: `paper` → Paper, `velocity` → Velocity, `bungeecord` → Waterfall. Removing an entry trims the Modrinth version *and* skips the matching Hangar step. |
| `DESCRIPTION` | all stores | Release description; falls back to a generic line. |
| `MODRINTH_PROJECT` | Modrinth | The **base62 project ID** from the Modrinth dashboard (the slug does not decode in `project_id`). The step needs `MODRINTH_PROJECT` *and* a non-empty `MOD_LOADERS`. |
| `HANGAR_PROJECT` | Hangar | A single Hangar project serving multiple platforms; per-platform steps run per the gate table above. |
| `HANGAR_CHANNEL` | Hangar | Defaults to `Release`. |
| `CURSEFORGE_PROJECT` | CurseForge | Numeric project id (CurseForge's API needs the id, not the slug). |
| `CURSEFORGE_GAME_VERSIONS` *(optional)* | CurseForge | Overrides the game-version list for CurseForge only (e.g. to drop a version CurseForge rejects). Falls back to `GAME_VERSIONS`. |

Secrets (Actions → secrets): `MODRINTH_TOKEN`, `HANGAR_KEY`, `CURSEFORGE_TOKEN`, optional
`DISCORD_URL` for the publish announcement. `ANNOUNCE_MISSING_KEY=true` makes the run
announce anything missing instead of failing silently.

Behavior notes:

- On a `v*` tag the version matches the tag; manual dispatches fall back to the Gradle
  `version` — use manual dispatches to test the pipeline without cutting a real release.
- The GitHub-release platform is deliberately not used by MCReleaser (`platforms:` is
  pinned per step); Gitea releases stay owned by the `build.yml` release flow.
- SpigotMC stays a manual publish step (MCReleaser has no SpigotMC module).

## Deploying to the FlareNet cluster

The cluster runs the servers as **StatefulSets** (`flarenet-proxy` ×2, `flarenet-lobby` ×2,
`flarenet-limbo`, `flarenet-build`, `flarenet-extraction` scaled to 0) in the
`minecraft` namespace; they all mount the shared `flarenet-template` PVC (host path
`/mnt/flarenet-template`) and deploy the **universal jar** on both sides.
At boot, mc-image-helper syncs each pod's `/config` (the template's role dir
merged with `global`) into the pod's server dir — it **adds and overwrites files
but never deletes files that left the template**.

```bash
# 1. install the freshly built universal jar into the template and drop the
#    previous version (a stale jar is synced again on the next boot and makes
#    the plugin load twice — always remove the old version file)
rm -f /mnt/flarenet-template/global/plugins/NoChatReports-*.jar \
      /mnt/flarenet-template/proxy/plugins/NoChatReports-*.jar
cp -v universal/build/libs/NoChatReports-<v>.jar /mnt/flarenet-template/global/plugins/
cp -v universal/build/libs/NoChatReports-<v>.jar /mnt/flarenet-template/proxy/plugins/

# 2. restart the services (backends first, proxy last)
kubectl rollout restart statefulset/flarenet-build statefulset/flarenet-limbo \
  statefulset/flarenet-lobby statefulset/flarenet-extraction \
  statefulset/flarenet-proxy -n minecraft
kubectl rollout status statefulset/<name> -n minecraft --timeout=180s

# 3. remove jars that older pods already synced into their server dirs
#    (the backends keep plugins in /data/plugins, the proxy in /server/plugins)
for pod in flarenet-build-0 flarenet-limbo-0 flarenet-lobby-0 flarenet-lobby-1; do
  kubectl exec -n minecraft "$pod" -- \
    sh -c "ls /data/plugins/NoChatReports-*.jar" || true
  kubectl exec -n minecraft "$pod" -- \
    sh -c "rm -f /data/plugins/NoChatReports-0.1.1.jar"* # replace with the old version
done
for pod in flarenet-proxy-0 flarenet-proxy-1; do
  kubectl exec -n minecraft "$pod" -- \
    sh -c "rm -f /server/plugins/NoChatReports-<old-version>.jar" # see note above
done

# 4. verify the pod actually runs the new jar
kubectl exec -n minecraft <pod> -- sha256sum /data/plugins/NoChatReports-*.jar # proxy: /server/plugins
kubectl logs -n minecraft <pod> --tail=50 | grep -a 'No-Chat-Reports protection is active'
```

Look for `protection is active` and — if a styled bridge issue returns — the
`Chat component bridge failed` warning that names the failing step.

An in-pod parity verifier was used during the styling work: a small reflection class
(`PodVerify`) loads the plugin's *shaded* classes from the shipped jar with the velocity
jar on the classpath, builds the status/author components through the real bridge and
asserts color/click/hover survived. Keep that pattern for any future styling change.

## Troubleshooting

| Symptom | Cause / fix |
|---|---|
| `Failed to bootstrap PacketEvents` | degraded mode: only the `server.properties` fix runs; check config/data dirs |
| `Chat component bridge failed` | adventure API drift on the host; check the named step against the host adventure version |
| Colors missing on the proxy | immutable-copy contract broken (see Architecture constraints #1) |
| Empty release | release job guard should fail first; check `dist/` staging in the run |
| `not a key/value entry` on startup | tolerant config parser warned about a hand-edited entry; fix `config.yml` |
| Re-running a published tag's release job fails with `404 page not found` | softprops' asset-overwrite delete route is unreliable on Gitea — the release **was already published successfully** before that point. Treat such a run as cosmetic-red, or bump to a new version tag instead of re-running. |

See also `VERIFY.md` for the manual checklist against a live server
(No-Chat-Reports client recognition, ping JSON, signed-chat checks).
