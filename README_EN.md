# Nearfold

[简体中文](./README.md) | **English**

> **Unofficial fork.**
> This project is derived from **LocationSpoofer**, whose repository is maintained by GitHub user [@HuangZhuoRui](https://github.com/HuangZhuoRui);
> the copyright holder named in the upstream `LICENSE` is **SuseOAA** (kept verbatim here; no claim is made about identity).
> The upstream repository <https://github.com/HuangZhuoRui/LocationSpoofer> was **archived on 2026-10-18** and its source code removed.
> This branch has been maintained by **ZenQing-Tao** since **2026-10-22**, based on upstream commit `dcbe620`.
> **This project is not affiliated with, endorsed by, or released on behalf of the upstream author/maintainer.**

Android system-level location and wireless-environment simulation framework based on KernelSU / APatch / Magisk + LSPosed (libxposed API 102).

> ⚠️ **Read before use**: for study, research and testing only — on your own devices, your own apps, or environments you are explicitly authorized to test. **Any illegal use is strictly prohibited.** See the disclaimer at the end.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/app_icon_dark.png">
    <img src="docs/images/app_icon_light.png" width="128" alt="Nearfold app icon">
  </picture>
</p>
<p align="center"><sub>Icon inspired by the 「缩地青符」 (Shrink-Earth Talisman).</sub></p>
<p align="center"><strong>Shrink the earth to an inch; travel a thousand miles a day.</strong></p>

**Nearfold** = *near* + *fold*, i.e. "folding what is far into what is near" — exactly what 缩地 means. Chinese name: **近地折叠**.

The 缩地青符 is a talisman said to compress a thousand miles into a handspan. In this project the motif is used only for **authorized, controlled location testing**.

## Contents

- [Provenance & License](#provenance--license) · [Differences from upstream](#differences-from-upstream) · [Features](#features)
- [Requirements](#requirements) · [Install](#install) · [Map & search configuration](#map--search-configuration)
- [Data & Privacy](#data--privacy) · [Build](#build) · [FAQ](#faq)
- [Disclaimer & Acceptable Use](#disclaimer--acceptable-use)
- [Credits & License](#credits--license) · [Contributing](#contributing) · [Feedback](#feedback)

---

## Provenance & License

| Item | Value |
| --- | --- |
| Original project | LocationSpoofer |
| Upstream maintainer | GitHub [@HuangZhuoRui](https://github.com/HuangZhuoRui) |
| Copyright holder (upstream LICENSE) | SuseOAA |
| Upstream repo | <https://github.com/HuangZhuoRui/LocationSpoofer> (archived 2026-10-18) |
| Upstream last commit | `dcbe620` |
| License | GNU General Public License v3.0 — see [`LICENSE`](./LICENSE) |
| Original copyright | Copyright © 2026 SuseOAA |
| Maintainer of this fork | ZenQing-Tao (since 2026-10-22) |
| Modification record | [`NOTICE`](./NOTICE) (per GPLv3 §5(a)) |

---

## Differences from upstream

| Item | Upstream | This fork |
| --- | --- | --- |
| Map keys | Third-party keys baked in | **No keys bundled**; injected via `local.yml` / env vars / in-app settings |
| Default basemap | AMap | **OSM vector tiles (MapLibre + OpenFreeMap)** — no key, no quota |
| Default search | AMap POI | **Photon** (falls back to Nominatim), no key required; built-in services limited to 8 searches/device/day |
| AMap / Baidu / Google | Enabled out of the box | Optional; bring your own key |
| App name | LocationSpoofer | **Nearfold** |
| Package name | `com.vincenthzr.locationspoofer` | `io.github.zenqingtao.nearfold` |

---

## Features

- **Location & physics simulation**: switchable engines (OSM / AMap / Baidu / Google); automatic WGS-84 / GCJ-02 / BD-09 handling; Ornstein-Uhlenbeck position jitter, gait lateral sway, road-network snapping with traffic-light waits, damped floating joystick.
- **Radio & sensor simulation**: Wi-Fi scan and connection state, 2G–5G NR cells, BLE beacons, GNSS constellation with NMEA sentences, pedometer/cadence coupling.
- **Route simulation**: multi-point path planning, stepless speed adjustment, real road-network snapping; loop and manual run modes.
- **Motion realism**: random intensity, speed fluctuation, per-kilometre pace curve, fatigue decay and first-kilometre bias — all adjustable and carried over with a data package.
- **Coordinate-system mapping**: stored internally as GCJ-02, converted per engine; you can force a specific system per target app.
- **Import / export**: places and routes, map configuration, cruise speed and motion realism can be exported and imported by section for easy device migration. API keys and the personal gait template are separate items, unchecked by default.

> This project makes no promise and provides no capability to bypass any third-party risk control, anti-fraud or detection mechanism. The relevant code exists solely for studying Android system interfaces and the location pipeline.

---

## Requirements

- Android 8.0+ (minSdk 26); Android 12 or newer recommended;
- Root: KernelSU / APatch / Magisk;
- LSPosed (libxposed API 102+);
- Enable the module in LSPosed and select its scope on first use.

---

## Install

Download the appropriate variant from [Releases](../../releases):

| Variant | Scope |
| --- | --- |
| `Nearfold-scoped-<abi>.apk` | Applies only to apps selected in the LSPosed scope |
| `Nearfold-global-<abi>.apk` | Hooks system services; applies device-wide |

Enable the module in LSPosed and restart the target app (some devices require a reboot).

> Debug builds may use a different signing key each time, so they **cannot be installed over an existing build** — uninstall first. Uninstalling clears local data.

> **Renaming note (from 3.3.0)**
> Starting with **3.3.0**, the project is renamed from `LocationSp_Next` to **Nearfold**, and the package name changes from `com.vincenthzr.locationspoofer` to `io.github.zenqingtao.nearfold`.
>
> Because Android identifies apps by package name, the old and new builds are treated as **two entirely separate apps**:
> - **You cannot upgrade in place** — uninstall the old version first;
> - Uninstalling **erases all local data** (saved places, tracks, routes, settings, keys);
> - You must **re-enable the module and re-select its scope in LSPosed**;
> - Export files (JSON) from the old version **can be imported directly** into the new one — the data format remains backward compatible.
>
> It is recommended to export a data package with the old version before uninstalling.

---

## Map & search configuration

No map keys are bundled. Configure via `local.yml` (git-ignored) or environment variables — see [`local.yml.example`](./local.yml.example).

| Variable | Purpose | Notes |
| --- | --- | --- |
| `AMAP_API_KEY` | AMap Android SDK (map / location / search) | Choose the **Android** platform; bind your package name + signing SHA1. Search APIs have a daily quota — do not share keys |
| `BAIDU_MAP_API_KEY` | Baidu Map Android SDK | Create an app of type **Android SDK**, bind package + SHA1 |
| `GOOGLE_MAPS_API_KEY` | Google Maps / Places | **Billed per request**; restrict by package + SHA1 + API allowlist |

Without any key the app still works: OSM basemap + Photon search (falls back to Nominatim).

### Search services

| Item | Detail |
| --- | --- |
| Default | [Photon](https://photon.komoot.io/) → falls back to [Nominatim](https://nominatim.org/) |
| Daily cap | **8 searches/device/day** for built-in services only (cache hits do not count) |
| Local cache | Results kept on device for 7 days, max 200 entries; only keyword + coordinates, no data packages downloaded, nothing uploaded |
| Custom endpoint | Settings → Map config; Nominatim-compatible URL, **does not consume the free quota** |
| Unlimited | AMap / Baidu / Google engines with your own key, or a custom search endpoint |

> The built-in services are community-run public instances; the daily cap exists to avoid overloading them, not to drive any purchase. This project offers no paid quota or subscription.

### Map attribution

- Base map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, vector tiles and styles by [OpenFreeMap](https://openfreemap.org/) (no key, no quota);
- Satellite imagery © [Esri](https://www.esri.com/) World Imagery;
- Follow each provider's attribution and terms when using AMap / Baidu / Google.

Attribution must not be removed or hidden.

---

## Data & Privacy

- While running, the app reads environment data **locally**: Wi-Fi scan results (SSID / BSSID / RSSI), cellular cells (including 5G NR), BLE beacons, sensors and location, so that the simulated environment stays self-consistent.
- This data is stored **only on your device** (app-private database) and is **never uploaded**; the project has no backend server.
- **Exported packages are in your hands.** Export files contain places, routes and settings; the "API keys" and "personal gait template" items are sensitive and unchecked by default. If you deliberately check them and share the file, you are disclosing that content voluntarily — assess the risk yourself.
- Network requests happen only when you use the corresponding feature:
  - map tiles: OpenFreeMap (default) / Esri (satellite) / a tile source you configure;
  - place search: Photon (default) / Nominatim (fallback) — fixed User-Agent, 1 req/s throttle, 8 searches/day cap; results cached locally only;
  - cloud environment data: WiGLE / OpenCellID (**only if you supply your own token**);
  - update check: GitHub API.
- Uninstalling the app removes all local data; you can also export or clear it from the app's data import/export screen.
- This project does not implement any environment-data upload or crowdsourcing. If you add such features in a fork, you are collecting other people's data and must comply with applicable privacy laws yourself.

---

## Build

JDK 17, Android SDK (compileSdk 37).

```bash
cp local.yml.example local.yml          # optional: your own keys
./gradlew :app:assembleScopedDebug
./gradlew :app:assembleGlobalDebug
```

CI:

| Workflow | Trigger | Purpose |
| --- | --- | --- |
| `.github/workflows/build-debug-apk.yml` | Manual (`workflow_dispatch`) | Produces installable debug APKs; requires no secrets |
| `.github/workflows/release.yml` | Push to `main` / `master` with a version bump, or manual | Builds with `KEYSTORE_*` secrets, signed for release |

---

## FAQ

**Map stays blank?**
The default basemap uses OpenFreeMap vector tiles. If it stays blank, make sure `tiles.openfreemap.org` is reachable, or switch to the AMap engine in settings (your own key, bound to the current package name and signature).

**In dark mode the map takes a moment to appear?**
The dark style has more layers, so first-time shader compilation is slower than in light mode. A progress hint is shown while loading and dismisses as soon as the style is ready and the first frame has been rendered; if it is still not ready after 2.5 seconds the hint also dismisses, so it never keeps covering the map.

**Search says "quota exhausted" or "daily free searches reached"?**

The two messages come from different sources — which one you see depends on the engine in use:

- **"Quota exhausted"**: you are on the AMap / Baidu / Google engine, and the quota belongs to the key you supplied. Use your own key and avoid sharing it.
- **"Daily free searches reached"**: you are on the built-in services (Photon / Nominatim), capped at 8 searches per device per day to avoid overloading public instances. For more, set a custom search endpoint, or switch to AMap / Baidu / Google with your own key (neither is capped by us).

**Search says "service unreachable"?**
Neither Photon nor Nominatim could be reached (common on some networks). Set a custom search endpoint in settings, or switch to the AMap engine with your own key.

**Signature conflict / cannot install on upgrade?**
Different builds (especially debug ones) use different signatures — uninstall first. Since **3.1.1** a fixed release signature is used, so later release builds can be installed over each other.

**Spoofing has no effect?**
Check that the module is enabled in LSPosed, that the target app is in scope, and restart the target app; the root solution can be set manually in settings.

**Moving to a new phone without redoing every setting?**
Use "Import / export data". Places and routes, map configuration, cruise speed and motion realism all come along. API keys and the personal gait template are unchecked by default — enable them if you need them.

---

## Disclaimer & Acceptable Use

**Read this section in full before use. Using this project means you acknowledge and accept all of the following.**

1. **Permitted use only.** This project is provided for study, research and communication, and for testing on your own devices/apps or environments you are explicitly authorized to test — location and coordinate-conversion testing, route replay, app compatibility checks, radio and sensor interface testing, and Android system interface research.

2. **Prohibited uses** include, but are not limited to:
   - faking attendance or check-ins, or forging movement or travel records to obtain assessments, rewards, subsidies or other benefits;
   - faking location for fraud, deception, false litigation or to evade supervision;
   - unauthorized interference with other devices, apps or systems, or circumventing third-party security mechanisms;
   - any use violating applicable law or third-party terms of service.

3. **Simulated data is not real.** All location, motion, satellite, Wi-Fi, cell, Bluetooth and sensor values produced by this project are simulated; they **do not represent the device's real position or real motion**, and must not be used as proof of presence, athletic performance, attendance or any other fact.

4. **Use at your own risk.** Using this project may violate third-party terms of service and may lead to account restrictions, bans or other consequences. **Users bear all risks and legal responsibility.** The authors and contributors accept no liability for any direct or indirect loss.

5. **No circumvention guarantees.** No guarantee is made that this project can bypass any third-party risk control, detection, anti-fraud or security mechanism; no support is provided for such purposes.

6. **Responsibility for local data and exported files.** Root access, module scope and exported data packages are managed by the user. Any consequence arising from a leaked export file, a device used by others, or misuse of a rooted environment is borne by the user.

7. **If such tools are prohibited where you live, stop using and delete this project and its derivatives immediately.**

8. **No warranty**, as set out in the GNU GPLv3, including but not limited to merchantability, fitness for a particular purpose and non-infringement.

9. **Severability.** If any provision of this section is held invalid or unenforceable, the remaining provisions stay in effect to the maximum extent permitted.

---

## Credits & License

### Donor acknowledgements

Thanks to the following friends who previously supported this project. **The current version accepts no donations**; this section is kept purely as a historical acknowledgement.

| Donor | Date |
| --- | --- |
| <img src="https://github.com/kgyyds.png?size=64" width="24" height="24" alt="kgyyds" /> [@kgyyds](https://github.com/kgyyds) | 2026-10 |

> Donations are unrelated to project functionality and constitute no purchase of services, custom support or service commitment.

### Contributors & License

- Thanks to the upstream author (named in the upstream LICENSE as **SuseOAA**), the upstream maintainer [@HuangZhuoRui](https://github.com/HuangZhuoRui), and all upstream contributors.
- Original work © 2026 SuseOAA; modifications © 2026 ZenQing-Tao.
- Distributed under [GNU GPLv3](./LICENSE); see [`NOTICE`](./NOTICE) for the modification record.
- Third-party components (AMap / Baidu / Google Maps / MapLibre / Room / Jetpack Compose, etc.) remain the property of their respective owners — see [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md).
- The app icon is an original work of this project, inspired by the 「缩地青符」 (Shrink-Earth Talisman).

**When distributing binaries, provide the corresponding complete source code and retain `LICENSE`, `NOTICE`, and the attribution and disclaimer above.**

---

## Contributing

- Read [`CONTRIBUTING_EN.md`](./CONTRIBUTING_EN.md) and [`CODE_OF_CONDUCT_EN.md`](./CODE_OF_CONDUCT_EN.md) before submitting;
- **Only defects in this program itself are accepted** (crashes, malfunctioning features, UI errors, build failures);
- **No support is provided for adapting to a specific third-party app**, nor for bypassing risk control, anti-cheat or platform verification;
- Derivatives distributed under the GPLv3 must retain the copyright notice, licence and disclaimer, and publish the corresponding source.

---

## Feedback

Please report problems via this repository's [Issues](../../issues); report security issues privately as described in [`SECURITY_EN.md`](./SECURITY_EN.md).

> This repository is not affiliated with the upstream author or any third-party community, and does not provide support on their behalf.