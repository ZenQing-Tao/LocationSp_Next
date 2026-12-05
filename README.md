# Nearfold

**简体中文** | [English](./README_EN.md)

> **非官方延续分支（unofficial fork）**
> 本项目源自 **LocationSpoofer**，上游仓库由 GitHub 用户 [@HuangZhuoRui](https://github.com/HuangZhuoRui) 维护；
> 上游 `LICENSE` 中的版权署名为 **SuseOAA**（本仓库原样保留该署名，未对其身份作任何认定）。
> 上游仓库 <https://github.com/HuangZhuoRui/LocationSpoofer> 已于 **2026-10-18 归档**，源码已从该仓库移除，仅保留说明页。
> 本仓库自 **2026-10-22** 起由 **ZenQing-Tao** 接手维护，代码基于上游最后一个提交 `dcbe620`。
> **本项目与上游作者/维护者无隶属关系，不代表其发布，也未获得其背书。**

基于 KernelSU / APatch / Magisk + LSPosed（libxposed API 102）的 Android 系统级虚拟定位与无线环境模拟框架。

> ⚠️ **使用前必读**：本项目仅供**学习、研究、交流**，以及在**自有设备、自有应用或已获得明确书面授权的环境**中做定位测试。**严禁用于任何违法用途**，详见文末「免责声明与使用限制」。

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/app_icon_dark.png">
    <img src="docs/images/app_icon_light.png" width="128" alt="Nearfold 应用图标">
  </picture>
</p>
<p align="center"><sub>图标灵感来源于「缩地青符」</sub></p>
<p align="center"><strong>缩地成寸，日行千里</strong></p>

**Nearfold** = *near* + *fold*，即「把远处折叠到近前」——正是「缩地」的字面意思。中文名 **近地折叠**。

「缩地青符」是传说中能缩千里为咫尺的符箓。这个意象在本项目中只用于**受控的定位测试**。

## 目录

- [来源与许可](#来源与许可) · [与上游的主要差异](#与上游的主要差异) · [功能](#功能)
- [环境要求](#环境要求) · [安装](#安装) · [地图与搜索服务配置](#地图与搜索服务配置)
- [数据与隐私](#数据与隐私) · [构建](#构建) · [常见问题](#常见问题)
- [免责声明与使用限制](#免责声明与使用限制)
- [致谢与许可](#致谢与许可) · [参与贡献](#参与贡献) · [反馈](#反馈)

---

## 来源与许可

| 项目 | 说明 |
| --- | --- |
| 原始项目 | LocationSpoofer |
| 上游仓库维护者 | GitHub [@HuangZhuoRui](https://github.com/HuangZhuoRui) |
| 版权署名（上游 LICENSE） | SuseOAA |
| 上游仓库 | <https://github.com/HuangZhuoRui/LocationSpoofer>（2026-10-18 归档） |
| 上游最后提交 | `dcbe620` |
| 许可证 | GNU General Public License v3.0（见 [`LICENSE`](./LICENSE)） |
| 原始版权 | Copyright © 2026 SuseOAA |
| 本分支维护者 | ZenQing-Tao（自 2026-10-22） |
| 修改记录 | 见 [`NOTICE`](./NOTICE)（依 GPLv3 §5(a) 标注） |

---

## 与上游的主要差异

| 项目 | 上游（归档前） | 本分支 |
| --- | --- | --- |
| 地图 Key | 构建产物内置第三方 Key | **不内置任何 Key**，由 `local.yml` / 环境变量 / App 内设置注入 |
| 默认底图 | 高德 | **OSM 矢量瓦片（MapLibre + OpenFreeMap）**，无需 Key、无调用配额 |
| 默认搜索 | 高德 POI | **Photon**（兜底 Nominatim），无需 Key；内置服务每设备每日 8 次上限 |
| 高德 / 百度 / Google | 内置即可用 | 保留为**可选引擎**，需使用者自备 Key |
| 应用名 | LocationSpoofer | **Nearfold** |
| 包名 | `com.vincenthzr.locationspoofer` | `io.github.zenqingtao.nearfold` |

---

## 功能

- **空间定位与物理仿真**：多引擎切换（OSM / 高德 / 百度 / Google）；WGS-84 / GCJ-02 / BD-09 自适应；Ornstein-Uhlenbeck 位置抖动、步态横向摇摆、路网拟合与红绿灯停候、悬浮窗阻尼摇杆。
- **无线电与传感器模拟**：Wi-Fi 扫描与连接态、2G–5G NR 小区、BLE 信标、GNSS 卫星矩阵与 NMEA 语句、计步与步频联动。
- **路线模拟**：多点路径规划、速度无级调节、实际路网拟合；支持循环 / 手动两种运行模式。
- **运动真实度**：随机强度、速度浮动、每公里配速曲线、体力衰减与首公里偏快，均可调并可随数据包迁移。
- **坐标系适配**：配置层统一以 GCJ-02 存储，按引擎转换为对应坐标系，可在设置中为目标应用强制指定。
- **数据导入导出**：位置与路线、地图配置、路线巡航档位、运动真实度按板块分类导出导入，便于换机迁移；API 密钥与个人步态模板独立成项、默认不勾选。

> 本项目不承诺、也不提供任何「绕过第三方风控 / 反检测 / 通过某平台校验」的能力保证。相关代码仅为研究 Android 系统接口与定位链路而存在。

---

## 环境要求

- Android 8.0+（minSdk 26），建议 Android 12 及以上；
- Root：KernelSU / APatch / Magisk 任一；
- LSPosed（libxposed API 102+）；
- 首次使用需在 LSPosed 中启用本模块并勾选作用域。

---

## 安装

从 [Releases](../../releases) 下载对应变体：

| 变体 | 说明 |
| --- | --- |
| `Nearfold-scoped-<abi>.apk` | 仅在 LSPosed 作用域中勾选的 App 内生效 |
| `Nearfold-global-<abi>.apk` | Hook 系统服务，对全设备生效 |

安装后在 LSPosed 中启用模块，重启目标应用（部分系统需重启设备）。

> 开发构建（debug 包）签名每次可能不同，**无法覆盖安装**，升级前请先卸载旧版本。卸载会清除本地数据（已保存地点、路线、root 方案配置等）。

> **3.3.0 起重命名说明（重要）**
> 自 **3.3.0** 起，项目由 `LocationSp_Next` 更名为 **Nearfold**，包名从
> `com.vincenthzr.locationspoofer` 改为 `io.github.zenqingtao.nearfold`。
>
> 包名一变，Android 会把新旧两个版本视为**两个完全独立的应用**，因此：
> - **无法覆盖升级**，必须先手动卸载旧版；
> - 卸载会**清除全部本地数据**（已保存地点、轨迹、路线、设置、Key）；
> - LSPosed 中的模块启用与作用域配置**需要重新勾选**；
> - 旧版的导出文件（JSON）可在新版「导入与导出数据」中**直接导入**，数据格式保持向下兼容。
>
> 建议在卸载前先用旧版导出一次数据包。

---

## 地图与搜索服务配置

本仓库**不内置任何第三方地图 Key**。Key 通过项目根目录的 `local.yml`（已被 `.gitignore` 忽略）或同名环境变量注入，模板见 [`local.yml.example`](./local.yml.example)。

| 变量 | 用途 | 说明 |
| --- | --- | --- |
| `AMAP_API_KEY` | 高德 Android SDK（地图 / 定位 / 搜索） | 平台选 **Android**，填写你自己的包名与签名 SHA1。SDK 免费，但**搜索类接口有每日配额**，多人共用同一个 Key 极易被打满 |
| `BAIDU_MAP_API_KEY` | 百度地图 Android SDK | 创建应用选 **Android SDK**，填写包名与签名 SHA1 |
| `GOOGLE_MAPS_API_KEY` | Google Maps / Places | **按次计费**，务必配置包名 + SHA1 + API 白名单，并在自己账号下控制用量 |

- 不配置任何 Key 也能正常使用：默认走 OSM 底图 + Photon 搜索（Photon 不可用时自动回退 Nominatim）；
- 也可在 App 内「设置 → 地图配置」临时填入自己的 Key；
- **请勿使用他人的 Key**：Key 绑定包名与签名，转借既无法生效，也违反各平台开发者协议。

### 搜索服务

| 项 | 说明 |
| --- | --- |
| 默认服务 | [Photon](https://photon.komoot.io/) → 失败时回退 [Nominatim](https://nominatim.org/) |
| 每日上限 | 每设备每天 **8 次**（仅限内置服务；缓存命中不计数） |
| 本地缓存 | 搜索结果保存在本机 7 天，最多 200 条；仅存关键词与坐标，不下载任何数据包、不上传 |
| 自定义地址 | 设置 → 地图配置填写 Nominatim 兼容接口，**不占用免费额度** |
| 不受限的方式 | 使用高德 / 百度 / Google 引擎并自备 Key，或自定义搜索地址 |

> 内置服务为社区公益实例，为避免过度占用导致被限流，才设置了每日上限；本项目不提供任何付费额度或订阅。

### 地图署名

- 底图数据 © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors，矢量瓦片与样式由 [OpenFreeMap](https://openfreemap.org/) 提供（免 Key、无配额）；
- 卫星影像 © [Esri](https://www.esri.com/) World Imagery；
- 使用高德 / 百度 / Google 引擎时，请遵守对应平台的署名与使用条款。

上述署名不得移除或隐藏。

---

## 数据与隐私

- App 在运行时会**在本机**读取环境信息：Wi-Fi 扫描结果（SSID / BSSID / RSSI）、蜂窝小区（含 5G NR）、BLE 信标、传感器与位置数据，用于让模拟的环境指纹保持自洽。
- 这些数据**仅保存在本机**数据库（`/data/data/io.github.zenqingtao.nearfold/databases/`），**不会上传到任何服务器**；本项目没有任何自建后端。
- **导出的数据包由你自己掌握。** 导出文件包含位置、路线、设置等信息，其中「API 密钥」与「个人步态模板」为敏感项，默认不勾选；若你主动勾选并分享该文件，等同于自愿披露这些内容，请自行评估风险。
- 只有在使用对应功能时才会发起网络请求：
  - 地图瓦片：OpenFreeMap（默认）/ Esri（卫星）/ 你自行配置的瓦片源；
  - 地点搜索：Photon（默认）/ Nominatim（兜底），固定 User-Agent、限流 1 次/秒、每日 8 次上限；结果缓存仅存于本机；
  - 云端环境数据：WiGLE / OpenCellID（**仅当你自行填入 Token**）；
  - 检查更新：GitHub API。
- 卸载 App 即删除全部本地数据；也可在「导入与导出数据」中自行导出或清除。
- 本项目不提供“环境数据上传 / 众包共享”功能。若你在此基础上二次开发此类功能，属于收集他人信息，需自行遵守《个人信息保护法》等适用法规。

---

## 构建

环境：JDK 17、Android SDK（compileSdk 37）。

```bash
# 可选：配置自己的地图 Key
cp local.yml.example local.yml

./gradlew :app:assembleScopedDebug    # 非全局方案
./gradlew :app:assembleGlobalDebug    # 全局方案
```

CI：

| Workflow | 触发方式 | 用途 |
| --- | --- | --- |
| `.github/workflows/build-debug-apk.yml` | 手动（`workflow_dispatch`） | 产出可直接安装的 debug 包，不需要任何密钥 |
| `.github/workflows/release.yml` | 推送到 `main` / `master` 且版本号变化，或手动触发 | 使用 `KEYSTORE_*` 密钥做正式签名并发布 Release |

---

## 常见问题

**地图一片空白？**
默认底图走 OpenFreeMap 矢量瓦片；若长期空白，请确认网络能访问 `tiles.openfreemap.org`，或到设置里切换到高德引擎（需你自己的 Key，且已绑定当前包名与签名）。

**深色模式下底图要等一会儿才出现？**
深色样式图层较多，首次编译着色器比浅色慢，加载期间会显示进度提示。样式就绪并渲染出第一帧后提示即自动收起；若超过 2.5 秒仍未就绪也会自动消失，不会一直遮挡地图。

**搜索提示「额度耗尽」或「今日免费搜索已达上限」？**

这两条提示来源不同，看你在用哪套引擎：

- **「额度耗尽」**：当前使用高德 / 百度 / Google 引擎，配额由所填 Key 决定。请使用自己申请的 Key，不要与他人共用。
- **「今日免费搜索已达上限」**：当前使用内置服务（Photon / Nominatim），每设备每天最多 8 次，用于避免过度占用公共实例。需要更高频次时，可填写自定义搜索地址，或切换到高德 / 百度 / Google 引擎并自备 Key（这两种方式不受限）。

**搜索提示「服务当前不可达」？**
说明 Photon 与 Nominatim 均连不上（常见于部分网络环境）。可在设置中填写可用的自定义搜索地址，或切换到高德引擎并使用自己的 Key。

**升级时提示签名冲突 / 无法安装？**
不同构建（尤其 debug 包）签名不同，需先卸载再安装。自 **3.1.1** 起使用固定发布签名，之后的正式版可直接覆盖升级。

**模拟定位不生效？**
确认 LSPosed 已启用模块、作用域已勾选目标 App，并重启目标 App；root 方案可在设置中手动指定。

**换手机后不想重调一遍参数？**
用「导入与导出数据」导出数据包即可。位置与路线、地图配置、路线巡航档位、运动真实度都会一并带过去；API 密钥与个人步态模板默认不勾选，需要时自行勾上。

---

## 免责声明与使用限制

**请在使用前完整阅读本节。使用本项目即表示你已知悉并接受以下全部内容。**

1. **仅限合法用途。** 本项目仅供**学习、研究、交流**，以及在**自有设备、自有应用或已获得明确书面授权的环境**中进行定位与坐标转换测试、路线回放、应用兼容性验证、无线环境与传感器接口测试、Android 系统接口研究。

2. **严禁用于违法或侵害他人权益的用途**，包括但不限于：
   - 虚假考勤、代打卡、伪造运动或出行记录以骗取考核、奖励、补贴或其他利益；
   - 伪造位置以实施欺诈、诈骗、虚假诉讼或规避监管；
   - 未经授权干预、干扰他人设备、应用或系统，或规避第三方服务的安全机制；
   - 任何违反所在地法律法规或第三方服务协议的行为。

3. **模拟数据不具真实性。** 本项目产生的位置、轨迹、卫星、Wi-Fi、基站、蓝牙与传感器数据均为模拟值，**不代表设备真实位置或真实运动状态**，不得作为实际到场、运动成绩、考勤或其他真实性证明。

4. **风险自担。** 使用本项目可能违反第三方应用的服务条款，并可能导致账号被限制、封禁或其他后果。**使用者应自行评估并承担全部风险与法律责任**，作者与贡献者不对任何直接或间接损失负责。

5. **不提供规避能力的承诺。** 本项目不承诺、也不保证能够绕过任何第三方平台的风控、检测、反作弊或安全机制，不提供此类用途的技术支持或咨询。

6. **本地数据与导出文件的保管责任。** Root 权限、模块作用域、导出的数据包均由使用者自行管理。因导出文件泄露、设备被他人使用或 Root 环境被滥用而产生的任何后果，由使用者自行承担。

7. **如所在地法律禁止此类工具的使用或分发，请立即停止使用并删除本项目及其衍生文件。**

8. **无担保。** 本项目按 GNU GPLv3 提供，不附带任何明示或默示担保，包括但不限于适销性、特定用途适用性与不侵权担保。

9. **条款可分性。** 若本节任何条款被认定为无效或不可执行，其余条款仍在最大范围内继续有效。

---

## 致谢与许可

### 捐赠支持

感谢以下朋友曾对本项目提供的捐赠支持。**当前版本不接受任何捐赠**，本节仅作为历史致谢保留。

| 捐赠者 | 时间 |
| --- | --- |
| <img src="https://github.com/kgyyds.png?size=64" width="24" height="24" alt="kgyyds" /> [@kgyyds](https://github.com/kgyyds) | 2026-10 |

> 捐赠与项目功能无关，也不构成任何购买服务、定制支持或服务承诺。

### 代码与文档贡献

- 感谢上游项目的作者（上游 `LICENSE` 署名为 **SuseOAA**）、仓库维护者 [@HuangZhuoRui](https://github.com/HuangZhuoRui) 及所有上游贡献者的工作。

### 许可信息

- 原始作品版权：**Copyright © 2026 SuseOAA**；
- 本分支修改部分版权：**Copyright © 2026 ZenQing-Tao**；
- 依 [GNU General Public License v3.0](./LICENSE) 分发，修改记录见 [`NOTICE`](./NOTICE)；
- 第三方组件（高德 / 百度 / Google Maps / MapLibre / Room / Jetpack Compose 等）版权归各自权利人所有，清单见 [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md)；
- 应用图标由本项目自制，灵感来源于「缩地青符」。

**分发本项目二进制时，请同时提供对应版本的完整源码，并保留 `LICENSE`、`NOTICE` 与本文件中的署名与免责声明。**

---

## 参与贡献

- 提交前请阅读 [`CONTRIBUTING.md`](./CONTRIBUTING.md) 与 [`CODE_OF_CONDUCT.md`](./CODE_OF_CONDUCT.md)；
- **本项目仅接受程序自身的缺陷报告**（崩溃、功能异常、界面错误、构建失败等）；
- **不提供针对特定第三方 App 的适配支持**，也不提供绕过风控、反作弊或平台校验的能力与技术支持；
- 按 GPLv3 分发衍生作品时，须保留版权声明、许可证与免责声明，并公开对应源码。

---

## 反馈

请通过本仓库的 [Issues](../../issues) 提交问题；安全相关问题请按 [`SECURITY.md`](./SECURITY.md) 私下报告。

> 本仓库与上游作者及任何第三方社群无隶属关系，不代其提供支持。