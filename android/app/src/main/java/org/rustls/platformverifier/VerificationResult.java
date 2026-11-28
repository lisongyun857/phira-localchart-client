package org.rustls.platformverifier;

/**
 * 与 rustls-platform-verifier 的 Kotlin 实现一致的顶层结果类。
 * Rust 端按 `org/rustls/platformverifier/VerificationResult` 查找并读取
 * public 字段 `code`（int）和 `message`（String）。
 */
public class VerificationResult {
    public final int code;
    public final String message;

    public VerificationResult(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
