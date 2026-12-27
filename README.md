# AITV

<p align="center">
  <img src="other/image/logo-1.png" width="108" alt="AITV Logo" />
</p>

<p align="center"><b>把「可编程网页首页」装进播放器 —— 手机与 TV 双端一体的开放影音内核</b></p>

<p align="center">
  <img alt="Version" src="https://img.shields.io/badge/Version-2.0.6-5B5BD6?style=flat-square" />
  <img alt="Flavors" src="https://img.shields.io/badge/Flavors-Mobile%20%7C%20Leanback-2F855A?style=flat-square" />
  <img alt="ApplicationId" src="https://img.shields.io/badge/Package-aitv4.okfm.cn-0EA5E9?style=flat-square" />
  <img alt="SDK" src="https://img.shields.io/badge/minSdk-24%20%7C%20compileSdk-37-111827?style=flat-square" />
  <img alt="License" src="https://img.shields.io/badge/License-GPL--3.0-555555?style=flat-square" />
</p>

> AITV 是一款基于 FongMi / CatVod 生态（上游 WebHTV）深度二次开发的 Android 影音播放器，应用包名 `aitv4.okfm.cn`，当前版本 `2.0.6`（versionCode `206`）。它不只是一个「播放壳」：通过 **WebHome 自定义网页首页 + App Native SDK**、**MPV / Media3 / IJK 多内核**、**局域网设备管理与多端同步**、**远程托管与播放回调 Webhook**，把界面、源、播放、同步和运维串成一套完整的开放体系。

---


## 界面预览

<p align="center"><img src="screenshots/aitv-tv.webp" alt="AITV · TV 端界面预览" width="92%" /></p>

<p align="center"><img src="screenshots/aitv-mobile.webp" alt="AITV · 手机端界面预览" width="92%" /></p>


## 核心特色

### 1. WebHome：用 HTML / CSS / JS 写你的专属首页
- **自定义网页首页（CSP 首页）**：告别固定原生模板，支持直接以 Web 页面承载首页推荐、片库与交互。
- **App Native SDK 桥接**：网页与原生播放器、站源、搜索、历史记录深度互通，界面由你定义，播放交给原生内核。
- **用户脚本扩展与调试工作台**：支持注入扩展脚本，并提供 Web 预览、Console、Network、Elements 调试面板；仓库内 `webhome-devkit/` 内置完整开发文档、主页模板、扩展示例与 AI skills。
- **站点注入与松散 JSON 智能归类**：自动识别零散接口返回结构并归类为可播放条目，兼容非标数据源。

### 2. 多内核播放：MPV + Media3(Exo) + IJK
- 三大播放器内核自由切换，原生内置杜比视界（`libdovi.a`）、杜比渲染/着色相关库（`libshaderc.a`）及 AV1 / VP9 等 native 解码扩展。
- 支持 **Java Jar / JS / Python（Chaquopy 嵌入运行时）** 三类 Spider 爬虫源，扩展能力完整。
- **Nostr / TMDB 推荐首页**，支持收藏、历史与跨页播放状态衔接。
- **DLNA 投屏与 MediaSession** 系统级媒体控制，支持 APP 代理域名匹配。

### 3. 源质量与网盘体验增强
- **网盘分享链接有效性检测**：提前识别失效分享，减少点开即死链的挫败感。
- **站点健康度学习与排序**：根据真实请求表现自动调整源优先级。
- **登录态学习与同步**：对需要登录态的站点保存并同步 Cookie / Token 状态。

### 4. 局域网管理、远程托管与多端同步
- **局域网管理后台（`/m`）**：在同一 Wi-Fi 下用浏览器直接管理文件、登录态、同步目录、站点注入、接口、壳代理、搜索与推送。
- **局域网设备一键同步**：配置、站源 Jar 数据、登录态、WebHome 数据、搜索记录、观看历史、收藏与设置均支持**逐项勾选同步**。
- **远程托管与多设备互联**：支持 Cloudflare Workers / Deno / Vercel / Go / Rust 多种中转绑定多台设备；其中 Go / Rust 中转支持 **WebSocket 实时通道**并自动回退 HTTP 轮询。
- **观影记录同步与 Webhook**：内置本地 HTTP API（`/api/playback/current`、`/api/playback/progress` 等），五种服务端方案共用同一回调 URL，方便接入 Emby / Jellyfin / 自建服务端等外部系统。
- **内置本地与局域网调试日志**，问题定位更直接。

---

## 双端形态与构建

| 维度 | 规格说明 |
| --- | --- |
| 应用版本 | `2.0.6`（versionCode `206`），包名 `aitv4.okfm.cn` |
| 双端 Flavor | `mobile`（手机触控）与 `leanback`（TV 大屏） |
| JDK / Gradle | JDK 21、Gradle Wrapper 9.5.1（AGP 9.2.1） |
| Python 运行时 | Python 3.10（Chaquopy 固定版本，用于 PY Spider） |
| Android SDK | compileSdk 37 / Build Tools 37.0.0 / minSdk 24 |

### 本地编译示例

```bash
# 手机端 arm64 Debug 包
./gradlew :app:assembleMobileArm64_v8aDebug

# TV 端 arm64 Debug 包
./gradlew :app:assembleLeanbackArm64_v8aDebug
```

> 提示：签名文件、`local.properties` 中的本地 SDK/签名路径未包含在本仓库中，本地构建前请按自身环境配置。仓库已排除编译中间目录（`build/`、`.gradle/`）与历史发布产物目录 `Release/`，保持纯源码干净状态。

---

## 目录导航

```text
app/                  主应用模块（含 mobile / leanback flavor 与内置 native 预编译库）
quickjs/              QuickJS 脚本引擎桥接模块
webhome-devkit/       WebHome 开发文档、主页模板、扩展示例与调试工具
gradle/               Gradle 版本目录与构建配置
build.gradle.kts      项目级构建配置
LICENSE.md            GNU GPL v3 许可证全文
```

开发文档入口：[`webhome-devkit/docs/应用完整开发文档.md`](webhome-devkit/docs/%E5%BA%94%E7%94%A8%E5%AE%8C%E6%95%B4%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3.md)

---

## 免责声明与开源许可

- 本项目为技术研究与影音播放器框架源码，**本身不预置、不存储、不分发任何受版权保护的影视内容**；用户自行配置的接口源与解析结果由其自行负责合规性。
- 本项目基于上游开源项目（FongMi / CatVod / WebHTV 等）二次开发，感谢原项目作者与社区贡献者。
- 本仓库代码遵循 **GNU GPL v3（详见 `LICENSE.md`）** 开源，分发或修改再发布时请遵守相同许可证要求并保留版权声明。


---

## 联系我们

<table>
  <tr>
    <td align="center" width="34%"><b>影视界频道</b><br><sub>资源发布 · 接口源更新 · 用户交流</sub></td>
    <td align="center" width="33%"><b>影视界官网（主力站点）</b><br><sub>最新版本下载与发布公告</sub></td>
    <td align="center" width="33%"><b>备用站点</b><br><sub>主站访问异常时使用</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="https://pd.qq.com/s/1sgooqme8"><b>点击加入频道 ↗</b></a><br><code>https://pd.qq.com/s/1sgooqme8</code></td>
    <td align="center"><a href="https://ooook.cn/"><b>https://ooook.cn/</b></a><br><sub>主力站点 · 点击直达</sub></td>
    <td align="center"><a href="https://okfm.cn/"><b>https://okfm.cn/</b></a><br><sub>备用站点 · 点击跳转</sub></td>
  </tr>
</table>

<p align="center">
  <sub>如果本项目对你有帮助，欢迎点亮右上角 ⭐ Star 支持影视界持续迭代。</sub>
</p>
