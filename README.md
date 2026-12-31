<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme/icon-dark.png" />
  <source media="(prefers-color-scheme: light)" srcset="docs/images/readme/icon-light.png" />
  <img src="docs/images/readme/icon-light.png" width="108" height="108" alt="NMcake课程表" />
</picture>

# NMcake课程表

**基于 SleepDown课程表 二改的 Android 课程表 · 适配广东理工职业学院 · 独立后端与更新源**

<p>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose" />
  <img src="https://img.shields.io/badge/Version-1.0.0-007AFF?style=flat-square" alt="Version 1.0.0" />
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/License-%E7%BD%B2%E5%90%8D%E9%9D%9E%E5%95%86%E4%B8%9A%20%C2%B7%20%E6%BA%90%E7%A0%81%E5%8F%AF%E8%A7%81%201.1-EA580C?style=flat-square" alt="License" /></a>
</p>

<p>
  <a href="https://github.com/nanguaxian-mooncake/NMcake/releases">GitHub Releases</a> ·
  <a href="https://gitee.com/wzhsbwssg/NMcake/releases">Gitee 发行版</a> ·
  <a href="#软件截图">软件截图</a> ·
  <a href="#二改内容">二改内容</a> ·
  <a href="#构建与签名">构建与签名</a> ·
  <a href="#许可证">许可证</a>
</p>

</div>

---

> [!IMPORTANT]
> 本项目基于 **SleepDown课程表** 修改；原作者：[xiaomanjun233](https://github.com/xiaomanjun233)；原项目：<https://github.com/xiaomanjun233/SleepDown-Schedule>。
>
> 本仓库是 **非官方修改版**，由 **南瓜馅月饼** 维护，与原作者无关，不代表原作者认可或参与维护。修改版继续适用原项目的 [SleepDown 署名非商业、源码可见许可 1.1](LICENSE.md)，第三方组件与资源许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 简介

**NMcake课程表** 是面向日常上课场景的 Android 原生课程表应用，在 [SleepDown课程表](https://github.com/xiaomanjun233/SleepDown-Schedule) 的基础上二改而来，主要变化：

- **全新身份**：应用名 `NMcake课程表`、包名 `com.nangua.nmcake`、K1 头像风图标（极简 / 看板，浅色 / 深色）。
- **广东理工职业学院适配**：内置 `gdpi.js` 教务适配与 `gdpi` 校园功能包，修复教务页面多段课程合并问题。
- **独立后端**：`https://nmcake.pwapi.cn`（Cloudflare Worker + KV / D1，Vercel 接入层转发），提供远程公告、隐私政策 / 用户协议配置、短口令分享与问题反馈。
- **独立更新源**：应用内更新检查指向 Gitee Releases `wzhsbwssg/NMcake`。
- **精简与本地优先**：移除安装统计、打赏、每日免费 / 托管 AI 与 AI 教务脚本自动上传；AI 能力仅保留用户自填 API Key（BYOK）与 ChatGPT 登录。

## 软件截图

> 截图来自 NMcake课程表 1.0.0；图中的课程、教师、教室与时间安排均为**演示用模拟数据**，不涉及任何真实个人信息。

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-week-light.jpg" alt="周视图（浅色）" /><br /><sub>周视图 · 浅色</sub></td>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-day-light.jpg" alt="日视图（浅色）" /><br /><sub>日视图 · 今日课程与下节课提醒</sub></td>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-week-dark.jpg" alt="周视图（深色）" /><br /><sub>周视图 · 深色</sub></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-campus.jpg" alt="校园生活" /><br /><sub>校园生活 · 学校账号 / 课表更新 / AI 助理</sub></td>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-import.jpg" alt="导入课表" /><br /><sub>导入课表 · 常规导入与教务系统导入</sub></td>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-import-preview.jpg" alt="导入预览" /><br /><sub>导入预览 · 核对后创建新课表</sub></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-adapters.jpg" alt="教务适配列表" /><br /><sub>教务适配 · 内置广东理工职业学院教务</sub></td>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-settings.jpg" alt="设置" /><br /><sub>设置页</sub></td>
    <td align="center" width="33%"><img src="docs/images/readme/nmcake-about.jpg" alt="关于应用" /><br /><sub>关于应用 · 修改版声明与署名</sub></td>
  </tr>
</table>

## 主要功能

- **课表视图**：日视图 / 周视图、一键回今天 / 回本周、自定义每周起始日、单双周、自定义上课时刻，支持多课表与多套按日期生效的作息方案（含午休等特殊课程、节假日与调休）。
- **重叠课程**：同一时段多门课程自动叠堆并显示角标，可展开查看与编辑，不强制拦截冲突。
- **提醒与桌面组件**：按实际上课时间精准触发课前提醒，支持上课自动静音 / 震动（含媒体音量联动）；提供多尺寸今日课程与今日助手桌面组件。
- **多方式导入**：支持课表口令 / 短口令、`.ics` 与 JSON 文件导入；「教务系统导入」可从在线适配库选择学校适配（含内置广东理工职业学院），也支持 AI 生成教务脚本并仅保存到本机「我的适配」。
- **AI 能力（BYOK）**：支持自填 API Key 与 ChatGPT 登录；今日助理可查询课表、作息、教学周与调休，修改课程或设置前先给出确认计划；对话与长期记忆保存在本机。
- **数据安全**：课表、设置、壁纸等核心数据保存在本地 Room 数据库；支持 `.sleepdown` 备份文件与 WebDAV 同步；兼容恢复官方 SleepDown 导出的 `.sleepdown` 备份。
- **问题反馈**：应用内「设置 → 问题反馈」可提交 Bug / 功能建议、查看处理进度与公开反馈列表。

## 广东理工职业学院适配

- **内置教务适配**：`gdpi.js`（`广东理工职业学院教务`），适配正方新版教务（`jwgl.gdpi.edu.cn`）。在「导入课表 → 教务系统导入 → 广东理工职业学院」中按提示通过学校服务大厅登录后导入；脚本会自动读取学年学期、校历与课表，并按学校作息生成节次。
- **校园功能包**：内置 `gdpi` 校园包（`campus_packs/gdpi.json`），提供学校账号与课表更新入口。
- **多段课程修复**：针对教务页面覆盖 `Array.prototype.filter` / `String.prototype.trim` 导致的课程合并异常做了兼容处理。
- 教务导入的登录凭据仅保存在本机；如学校调整教务页面结构，适配可能需要更新。

## 云端服务

后端源码独立维护（不在本仓库内），线上地址为 `https://nmcake.pwapi.cn`：

| 能力 | 说明 |
| --- | --- |
| 远程配置 `GET /api/v1/bootstrap` | 下发公告、隐私政策 / 用户协议摘要与共享视图开关，支持 ETag / 304 |
| 短口令分享 `POST /api/v1/short-codes` | 生成 10 位短口令（15 分钟有效），用于课表口令分享 |
| 问题反馈 `/api/v1/feedback/*` | 提交、查询本人反馈与公开反馈列表；管理后台地址 `https://nmcake.pwapi.cn/admin` |

- 隐私政策与用户协议：可在应用内「关于应用 → 隐私政策 / 使用许可」查看，也可通过管理后台远程更新版本。
- 反馈也可在 [GitHub Issues](https://github.com/nanguaxian-mooncake/NMcake/issues) 提交。

## 下载与版本

- **当前版本**：`1.0.0`（`versionCode 1`），包名 `com.nangua.nmcake`，最低 Android 8.0（API 26），目标 SDK 36。
- **GitHub Releases**：<https://github.com/nanguaxian-mooncake/NMcake/releases/tag/v1.0.0>（资产 `NMcake-1.0.0.apk`）
- **Gitee Releases（应用内更新源）**：<https://gitee.com/wzhsbwssg/NMcake/releases/tag/v1.0.0>（资产 `NMcake-1.0.0.apk`）
- **ColorOS 课程组件**：tag `course-component-1.0.0`，资产 `NMcake-ColorOS-Course-Component.apk`（与主应用同一签名）

> 主应用与 ColorOS 组件使用同一张新签名证书（CN=NMcake），与官方 SleepDown 的签名不同，无法覆盖安装官方版本；如需迁移请先导出 `.sleepdown` 备份，再在 NMcake课程表 中恢复。

## 构建与签名

克隆仓库后即可使用 Gradle Wrapper 构建（需要 JDK 17 与 Android SDK，建议放在纯英文路径下构建）：

```bash
git clone https://github.com/nanguaxian-mooncake/NMcake.git
# 或
git clone https://gitee.com/wzhsbwssg/NMcake.git
```

```powershell
# Debug 包（无需签名配置）
.\gradlew.bat :app:assembleDebug --console=plain

# Release 包：需要先配置签名环境变量（keystore 不随仓库分发）
$env:NMCAKE_RELEASE_STORE_FILE = "D:/path/to/nmcake-release.jks"
$env:NMCAKE_RELEASE_STORE_PASSWORD = "<storePassword>"
$env:NMCAKE_RELEASE_KEY_ALIAS = "nmcake"
$env:NMCAKE_RELEASE_KEY_PASSWORD = "<keyPassword>"
.\gradlew.bat :app:assembleRelease --console=plain

# ColorOS 课程组件（与主应用共用同一套签名变量）
.\gradlew.bat :coloros-wakeup-proxy:assembleRelease --console=plain
```

- 主应用产物：`app/build/outputs/apk/release/`；ColorOS 组件产物：`coloros-wakeup-proxy/build/outputs/apk/release/`。
- 更多开发文档见 [docs/README.md](docs/README.md)。

## 仓库结构

```text
NMcake/
├── app/                        # 主应用（Jetpack Compose，包名 com.nangua.nmcake）
│   ├── src/main/java/com/nangua/nmcake/
│   │   ├── app/                # 入口、顶层状态与页面装配
│   │   ├── core/               # 身份、偏好、远程配置、法律同意、壁纸等
│   │   ├── data/               # Room 数据库、仓库与偏好
│   │   ├── domain/             # 课表、作息、提醒、校园等规则
│   │   ├── feature/            # 首页、导入、AI、设置、提醒、小组件、反馈等
│   │   ├── glow/ glass/ backdrop/ ui/ transition/  # 视效与公共 UI
│   │   └── platform/coloros/   # ColorOS 状态栏回顶
│   ├── src/main/assets/        # 内置更新日志、校园功能包、gdpi.js 适配
│   └── schemas/                # Room 数据库结构
├── coloros-wakeup-proxy/       # 可选 ColorOS 独立课程组件
├── schedule-domain/            # 纯 JVM 课表时间与日期规则模块
├── agent-runtime/              # 纯 JVM AI 工具循环模块
├── sleepdown-backdrop/         # 背景采样与液态玻璃引擎
├── third_party/coui-kit/       # COUI-Kit 凝光组件库
├── docs/                       # 开发文档与 README 图片
├── scripts/                    # 构建、检查脚本
└── benchmark/                  # Macrobenchmark
```

## 二改内容

1. **应用身份**：应用名改为 `NMcake课程表`（英文 `NMcake Schedule`），`applicationId` / `namespace` / Kotlin 包改为 `com.nangua.nmcake`，版本号 `1.0.0`（`versionCode 1`）；图标替换为 K1 头像风方案（浅色 / 深色、极简 / 看板）。
2. **品牌文案**：用户可见的 `SleepDown` 品牌文案替换为 `NMcake`，保留原作者署名与第三方声明；备份文件名、ICS `PRODID`、User-Agent 等同步改为 NMcake。
3. **关于页与法律文本**：关于页更新为维护者「南瓜馅月饼」、项目仓库、Issues 与修改版声明；重写中英文隐私政策与用户协议，说明由 Vercel 接入并转发至 Cloudflare Workers；删除打赏入口与安装统计开关。
4. **移除旧云端功能**：移除安装统计上报、打赏与支持者名单、每日免费 / 托管 AI（含配额、托管策略与密钥下发）、AI 教务脚本自动上传（AI 生成的脚本仅保存到本机「我的适配」）。
5. **独立后端与更新源**：远程配置仅保留 `bootstrap`（`schemaVersion` / `serverTime` / `notices` / `agreements` / `transitions`）；新增短口令、反馈与管理后台；更新检查指向 Gitee `wzhsbwssg/NMcake`，组件资产名 `NMcake-ColorOS-Course-Component.apk`。
6. **广东理工职业学院适配**：内置 `gdpi.js` 教务适配与 `gdpi` 校园包，`maintainer` 改为「南瓜馅月饼」，修复多段课程合并异常。
7. **兼容保留**：继续使用 `.sleepdown` 备份格式与 `X-SleepDown-*` 请求头、偏好键名等内部标识，以便恢复官方 SleepDown 备份并复用接口约定；备份恢复白名单允许官方 SleepDown 与 NMcake 导出的备份。

## 第三方项目与致谢

- 原项目：[xiaomanjun233/SleepDown-Schedule](https://github.com/xiaomanjun233/SleepDown-Schedule)（本项目的基础，署名非商业、源码可见许可 1.1）
- [ItosEO/COUI-Kit](https://github.com/ItosEO/COUI-Kit)（MPL-2.0）
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Apache-2.0）
- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)（Apache-2.0）
- [ShiGuangSchedule/shiguang_warehouse](https://github.com/ShiGuangSchedule/shiguang_warehouse)（MIT）
- [HaoZai000/edu-ai-dock](https://github.com/HaoZai000/edu-ai-dock)
- [RikkaApps/Shizuku-API](https://github.com/RikkaApps/Shizuku-API)（MIT）、[Square OkHttp / Okio](https://github.com/square/okhttp)（Apache-2.0）

完整来源与许可声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 许可证

本项目沿用原项目的 [SleepDown 署名非商业、源码可见许可 1.1](LICENSE.md)，**不是 OSI 定义的开源许可证**。

- **允许**：个人、非商业地查看、克隆、编译与修改；在满足许可条件时分发修改版。
- **修改版要求**：对外提供时须同步公开可查看的对应源代码，并在发布页与 App 内显著标注“本项目基于 SleepDown课程表 修改”、原作者 `xiaomanjun233`、原项目链接与主要修改内容；完整保留本许可、原始版权声明与 `THIRD_PARTY_NOTICES.md`。
- **禁止**：商业使用、移除或弱化署名、冒充官方版本、使用与原版混淆的名称 / 包名 / 图标（除非取得原作者书面授权）。

第三方组件与资源继续适用各自许可证，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 联系与反馈

- 维护者：南瓜馅月饼
- 邮箱：<yjhsbwssg@163.com>
- Issues：<https://github.com/nanguaxian-mooncake/NMcake/issues>
- 仓库：GitHub <https://github.com/nanguaxian-mooncake/NMcake> · Gitee <https://gitee.com/wzhsbwssg/NMcake>
