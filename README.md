# Phira Community

Phira 的非官方社区修改版客户端（Android），附带一套自建谱面服务端。

> 本项目基于 [TeamFlos/phira](https://github.com/TeamFlos/phira) 修改，**不是官方项目**，与 TeamFlos 及 Phira 官方团队没有任何隶属或背书关系。
>
> 本项目按 **GNU General Public License v3.0** 分发（见 [LICENSE](./LICENSE)），所有修改内容与版权归属见 [NOTICE.md](./NOTICE.md)。

## 与原版的区别

- **Android 应用外壳**：上游仓库不含 Android 打包工程，本项目补充了 `android/` 目录（Activity、Surface、Gradle 配置、固定调试签名），并可通过 GitHub Actions 构建 debug APK。
- **Android 兼容性修复**：补齐 miniquad/prpr 需要的 Java 组件（输入框、证书校验、剪贴板、文件导入/导出、打开网页），修复触摸时间戳缺失导致点按音符判定失效、启动崩溃、游戏内音量键失效等问题。
- **自建谱面服务（实验性，默认关闭）**：联机房间的房主可以上传本地谱面到自建服务，其他玩家进入房间后自动下载并加载；本地谱面使用保留谱面 ID `-1`，与官方谱面 ID 空间隔离，官方谱面仍然照常下载。谱面在服务端只保留 3 天，单谱上限 50MB，且**不会向 Phira 官方排行榜上报成绩**。
- **配套服务端**：`server/` 为独立维护的 [phira-mp-node](https://github.com/lisongyun857/phira-mp-node) 副本（Apache-2.0），在原多人服务器基础上新增了本地谱面的上传/查询/下载接口与过期清理。

## 功能说明

### 自建谱面服务

1. 客户端在「设置 → 自建谱面服务」中填写服务地址（默认使用本项目作者的演示服务，可留空或改成自己的部署地址）。
2. 联机房间的**房主**在选谱阶段点击本地谱面即可上传，上传成功后房间自动选中该谱面。
3. 其他玩家进入房间后会从该地址下载谱面并缓存到本地（`custom/local-<hash>.zip`）。
4. 缓存与服务端一致，超过 3 天自动清理。

> 该功能默认关闭，未填写服务地址时客户端行为与官方版本完全一致。

### 成绩与排行榜

本项目**不会**向 Phira 官方服务器上传成绩。官方客户端的成绩编码器属于闭源模块（`#[cfg(closed)]`），公开仓库中不包含该实现，因此联机房间内显示的是「中止」而不是成绩。这是已知限制。

## 构建

### GitHub Actions（推荐）

推送到 `main` 后，工作流 `.github/workflows/android.yml` 会交叉编译 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三个 ABI 并产出 debug APK（artifact 名称 `phira-community-debug-apk`）。

> **注意**：仓库中不包含官方美术、角色、音频资源（版权原因）。CI 构建会使用纯色渐变背景、下载的开源字体（Noto Sans SC）和上游自带的 UI 资源，因此主界面的角色立绘与背景不会显示为官方样式。如需完整显示，请在遵守官方资源许可的前提下自行准备 `assets/background.jpg`、`assets/font.ttf`、`assets/res/`、`assets/mod/`、`assets/flavor` 后再打包。

### 本地构建

```bash
# Rust 动态库（需要 Android NDK）
cargo build -p phira --no-default-features --target aarch64-linux-android

# APK（需要 Android SDK + JDK 17）
gradle -p android assembleDebug
```

`android/debug.keystore` 是固定口令（`android`）的**调试签名**，仅用于让 CI 产物可以覆盖安装，不可用于正式发布。自行发布请替换为自己的签名。

## 目录结构

```
phira/            客户端 Rust 代码（上游主体 + 本地谱面服务）
prpr/             渲染与游戏核心（上游）
android/          Android 应用外壳（本项目新增）
server/           自建服务器（phira-mp-node 副本，Apache-2.0）
.github/          Android 构建工作流
```

## 版权与许可

- 主项目：GNU General Public License v3.0，© TeamFlos 及 Phira 贡献者。
- 本修改版：© 2026 Phira Community contributors，同样以 GPL-3.0 分发。
- `server/`：Apache License 2.0，衍生自 [TeamFlos/phira-mp](https://github.com/TeamFlos/phira-mp)，详见 `server/LICENSE` 与 `server/NOTICE`。
- 第三方依赖（macroquad、miniquad、prpr、phira-mp-client、rustls-platform-verifier 等）遵循各自许可证。
- 详细修改记录与第三方组件清单见 [NOTICE.md](./NOTICE.md)。

「Phira」名称、官方图标及官方游戏资源的相关权利归其各自权利人所有。本项目以不同包名（`com.community.phira`）分发，仅用于区分，不代表官方。

## 上游项目

- 源码：<https://github.com/TeamFlos/phira>
- 官方下载与社区：见上游 [README](./README-zh_CN.md)
