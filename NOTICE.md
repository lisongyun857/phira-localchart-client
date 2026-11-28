# NOTICE

## 项目来源

本仓库（Phira Community）是 [TeamFlos/phira](https://github.com/TeamFlos/phira) 的修改版，
基线上游提交为 `36d2669e2e3a2c17dba21bf7d1f868d00b1052ce`（2026-11-25）。

本项目不是官方发布，与 TeamFlos 及 Phira 官方团队没有任何隶属、合作或背书关系。

## 版权归属

- 上游客户端代码：Copyright © TeamFlos 及 Phira 贡献者，以 GNU GPL v3.0 授权。
- 本修改版的修改部分：Copyright © 2026 Phira Community contributors，同样以 GNU GPL v3.0 授权。
- `server/` 目录：Copyright © 2026 phira-mp-node contributors，以 Apache License 2.0 授权，
  协议定义与行为衍生自 [TeamFlos/phira-mp](https://github.com/TeamFlos/phira-mp)（Apache-2.0）。

许可证全文：根目录 [LICENSE](./LICENSE)（GPL-3.0）、[server/LICENSE](./server/LICENSE)（Apache-2.0）。

## 修改说明

依据 GPL-3.0 第 5(a) 条，此处说明本修改版对上游所做的实质性改动。完整差异可通过
`git log --oneline 36d2669..HEAD` 查看。

### 新增

| 路径 | 说明 |
| --- | --- |
| `android/` | Android 应用外壳：`MainActivity`/`QuadSurface`、`quad_native.QuadNative`、`moe.mivik.inputbox.InputBox`、`org.rustls.platformverifier.*`、Gradle 工程、固定调试签名 `debug.keystore`、启动图标 |
| `phira/src/local_chart.rs` | 自建谱面服务的客户端实现：上传、房间谱面查询、下载与 3 天缓存清理 |
| `server/` | 自建的多人服务器副本（phira-mp-node），新增本地谱面上传/查询/下载接口、`-1` 选谱与过期清理 |
| `.github/workflows/android.yml` | 三 ABI 交叉编译 + debug APK 构建 |

### 修改（上游文件）

| 路径 | 修改内容 |
| --- | --- |
| `phira/src/mp/panel.rs` | 本地谱面的上传入口、下载任务、开局加载与 `-1` 谱面兜底 |
| `phira/src/mp/` 其他 | 与 `panel.rs` 配套的房间交互改动 |
| `phira/src/page/settings.rs` | 新增「自建谱面服务地址」设置项 |
| `phira/src/charts_view.rs` | 房间内点击本地谱面触发上传 |
| `phira/src/data.rs` | 新增 `local_chart_api` 配置字段 |
| `phira/src/lib.rs` | 启动时清理过期本地谱面缓存 |
| `phira/locales/{zh-CN,en-US}/*.ftl` | 新增界面文案 |
| `.github/workflows/check.yml`、`pr-build.yml` | 移除上游工作流，仅保留 Android 构建 |

### 移除

- 上游的 `check.yml`、`pr-build.yml` 两个 CI 工作流（本仓库只保留 Android 构建）。

## 未包含的内容

- **官方美术、角色立绘、背景、音频与字体资源**：这些资源版权归官方所有，本仓库不包含，
  构建时会使用占位背景与开源的 Noto Sans SC 字体。
- **官方成绩上传编码器**：上游以 `#[cfg(closed)]` 闭源实现，公开仓库中不存在，因此本项目
  无法向 Phira 官方服务器上传成绩。

## 第三方组件

| 组件 | 许可证 |
| --- | --- |
| [TeamFlos/phira](https://github.com/TeamFlos/phira) | GPL-3.0 |
| [macroquad](https://github.com/not-fl3/macroquad) / [miniquad](https://github.com/not-fl3/miniquad) | MIT / MIT-Apache-2.0 |
| [Mivik/prpr-miniquad](https://github.com/Mivik/prpr-miniquad) | MIT |
| [TeamFlos/phira-mp](https://github.com/TeamFlos/phira-mp) | Apache-2.0 |
| [rustls-platform-verifier](https://github.com/rustls/rustls-platform-verifier) | MIT / Apache-2.0 |
| [Noto Sans SC](https://github.com/notofonts/noto-cjk)（仅构建时下载） | SIL Open Font License 1.1 |

其余 Rust / npm 依赖的许可证见 `Cargo.lock` 与 `server/package-lock.json`。

## 商标与名称

「Phira」名称、官方图标和相关标识的权利归其各自权利人所有。本项目使用不同的包名
（`com.community.phira`）与「Phira Community」名称，仅用于区分本修改版，不表示官方认可。
