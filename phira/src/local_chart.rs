//! 自建谱面服务：房间内上传本地谱面、其他玩家下载缓存。
//!
//! 服务端接口（默认沿用现有域名，可在设置里修改）：
//! - `POST /api/local-charts/upload`：房主上传本地谱面 zip（上限 50MB，保留 3 天）
//! - `GET  /api/local-charts/room?roomId=...`：查询房间绑定的本地谱面
//! - `GET  /api/local-charts/<hash>`：下载谱面 zip

use crate::{client::basic_client_builder, dir, get_data};
use anyhow::{anyhow, bail, Context, Result};
use base64::{engine::general_purpose::STANDARD, Engine};
use serde::de::DeserializeOwned;
use serde::Deserialize;
use std::io::Cursor;
use std::path::Path;

/// 选中本地谱面时使用的保留 ID
pub const LOCAL_CHART_ID: i32 = -1;
/// 单谱上限，与服务端保持一致
pub const MAX_CHART_BYTES: usize = 50 * 1024 * 1024;
/// 默认谱面服务地址
pub const DEFAULT_API_BASE: &str = "https://login-phira.lisongyun.top";

#[derive(Clone, Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ChartMeta {
    pub hash: String,
    pub name: String,
}

#[derive(Deserialize)]
struct ApiResp<T> {
    ok: bool,
    data: Option<T>,
    error: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct RoomChartData {
    chart: Option<ChartMeta>,
}

/// 当前配置的谱面服务地址；返回 `None` 表示未配置（功能关闭）
pub fn api_base() -> Option<String> {
    let configured = get_data()
        .local_chart_api
        .as_deref()
        .map(str::trim)
        .unwrap_or_default();
    let value = if configured.is_empty() { DEFAULT_API_BASE } else { configured };
    let value = value.trim_end_matches('/');
    if value.is_empty() {
        None
    } else {
        Some(value.to_owned())
    }
}

pub fn local_file_name(hash: &str) -> String {
    format!("custom/local-{hash}.zip")
}

/// 是否为本地谱面缓存（`custom/local-<hash>.zip`）。
///
/// 这类文件只在联机房间内使用，不能作为普通谱面参与主界面/谱面列表展示，
/// 否则会因缓存是 zip 文件而非目录导致 `Dir::new` 失败。
pub fn is_local_cache_path(path: &str) -> bool {
    let Some(name) = path.strip_prefix("custom/") else {
        return false;
    };
    name.starts_with("local-") && name.ends_with(".zip")
}

async fn parse_resp<T: DeserializeOwned>(resp: reqwest::Response) -> Result<T> {
    let status = resp.status();
    let text = resp.text().await.context("读取谱面服务响应失败")?;
    match serde_json::from_str::<ApiResp<T>>(&text) {
        Ok(parsed) if parsed.ok => parsed.data.ok_or_else(|| anyhow!("谱面服务响应缺少数据")),
        Ok(parsed) => bail!(
            "{}",
            parsed.error.unwrap_or_else(|| format!("谱面服务请求失败（{status}）"))
        ),
        Err(_) => bail!("谱面服务响应异常（{status}）：{text}"),
    }
}

fn read_chart_zip(local_path: &str) -> Result<Vec<u8>> {
    let path = format!("{}/{local_path}", dir::charts()?);
    let path = Path::new(&path);
    let bytes = if path.is_file() {
        std::fs::read(path).with_context(|| format!("读取谱面失败：{}", path.display()))?
    } else {
        let mut bytes = Vec::new();
        crate::scene::compress_folder(path, &mut Cursor::new(&mut bytes))
            .context("打包本地谱面失败")?;
        bytes
    };
    if bytes.is_empty() {
        bail!("本地谱面为空");
    }
    if bytes.len() > MAX_CHART_BYTES {
        bail!("谱面文件超过 50MB 上限");
    }
    Ok(bytes)
}

/// 清理本地谱面缓存：删除超过 3 天的 `custom/local-*.zip`。
///
/// 服务端只保留 3 天，客户端缓存也按同样规则清理。
pub fn clean_expired_cache() {
    const TTL: u64 = 3 * 24 * 60 * 60;
    let Ok(custom_dir) = dir::custom_charts() else { return };
    let Ok(entries) = std::fs::read_dir(&custom_dir) else { return };
    let now = std::time::SystemTime::now();
    for entry in entries.flatten() {
        let name = entry.file_name();
        let Some(name) = name.to_str() else { continue };
        if !name.starts_with("local-") || !name.ends_with(".zip") {
            continue;
        }
        let Ok(meta) = entry.metadata() else { continue };
        let expired = meta
            .modified()
            .ok()
            .and_then(|time| now.duration_since(time).ok())
            .is_some_and(|age| age.as_secs() > TTL);
        if expired {
            let _ = std::fs::remove_file(entry.path());
        }
    }
}

/// 房主上传本地谱面，返回服务端登记信息
pub async fn upload(local_path: &str, name: &str, room_id: &str) -> Result<ChartMeta> {
    let Some(base) = api_base() else {
        bail!("未配置谱面服务地址");
    };
    let token = crate::client::Client::authenticated_token().await?;
    let bytes = read_chart_zip(local_path)?;
    let resp = basic_client_builder()
        .build()?
        .post(format!("{base}/api/local-charts/upload"))
        .header("Authorization", format!("Bearer {token}"))
        .header("X-Chart-Name", STANDARD.encode(name))
        .header("X-Room-Id", room_id)
        .header("Content-Type", "application/zip")
        .body(bytes)
        .send()
        .await
        .context("上传本地谱面失败")?;
    parse_resp(resp).await
}

/// 查询房间当前绑定的本地谱面
pub async fn room_chart(room_id: &str) -> Result<Option<ChartMeta>> {
    let Some(base) = api_base() else {
        bail!("未配置谱面服务地址");
    };
    let token = crate::client::Client::authenticated_token().await?;
    let resp = basic_client_builder()
        .build()?
        .get(format!("{base}/api/local-charts/room"))
        .query(&[("roomId", room_id)])
        .header("Authorization", format!("Bearer {token}"))
        .send()
        .await
        .context("查询房间谱面失败")?;
    let data: RoomChartData = parse_resp(resp).await?;
    Ok(data.chart)
}

/// 下载房间谱面到 `custom/local-<hash>.zip`；已存在则直接复用缓存
pub async fn download_and_cache(hash: &str) -> Result<String> {
    let Some(base) = api_base() else {
        bail!("未配置谱面服务地址");
    };
    if hash.len() != 64 || !hash.chars().all(|c| c.is_ascii_hexdigit()) {
        bail!("谱面标识无效");
    }
    dir::custom_charts()?;
    let local_path = local_file_name(hash);
    let target = format!("{}/{local_path}", dir::charts()?);
    if Path::new(&target).exists() {
        return Ok(local_path);
    }

    let bytes = basic_client_builder()
        .build()?
        .get(format!("{base}/api/local-charts/{hash}"))
        .send()
        .await
        .context("下载本地谱面失败")?
        .error_for_status()
        .context("下载本地谱面失败")?
        .bytes()
        .await
        .context("读取本地谱面失败")?;
    if bytes.is_empty() {
        bail!("下载到的谱面为空");
    }
    if bytes.len() > MAX_CHART_BYTES {
        bail!("谱面文件超过 50MB 上限");
    }

    let tmp = format!("{target}.part");
    tokio::fs::write(&tmp, &bytes)
        .await
        .with_context(|| format!("写入谱面失败：{tmp}"))?;
    tokio::fs::rename(&tmp, &target)
        .await
        .with_context(|| format!("保存谱面失败：{target}"))?;
    Ok(local_path)
}
