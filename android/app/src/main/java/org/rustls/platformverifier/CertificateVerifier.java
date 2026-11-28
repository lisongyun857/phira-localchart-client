package org.rustls.platformverifier;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.security.KeyStore;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateException;import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.CertificateRevokedException;
import java.security.cert.X509Certificate;
import java.util.List;

import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * rustls-platform-verifier 期望的 Android 组件（官方以 AAR 的 Kotlin 实现提供）。
 *
 * 类名、方法签名与 VerificationResult 的字段必须与 Rust 端一致：
 * verifyCertificateChain(Context, String, String, String[], byte[], long, byte[][])
 * -> VerificationResult { int code; String message; }
 */
public class CertificateVerifier {
    private static final int OK = 0;
    private static final int UNAVAILABLE = 1;
    private static final int EXPIRED = 2;
    private static final int UNKNOWN_CERT = 3;
    private static final int REVOKED = 4;
    private static final int INVALID_ENCODING = 5;
    private static final int INVALID_EXTENSION = 6;

    public static VerificationResult verifyCertificateChain(
            Context context,
            String host,
            String authType,
            String[] allowedEkus,
            byte[] ocspResponse,
            long nowMillis,
            byte[][] certChain) {
        try {
            if (certChain == null || certChain.length == 0) {
                return new VerificationResult(INVALID_ENCODING, "empty certificate chain");
            }

            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            X509Certificate[] certs = new X509Certificate[certChain.length];
            for (int i = 0; i < certChain.length; i++) {
                certs[i] = (X509Certificate) cf.generateCertificate(
                        new ByteArrayInputStream(certChain[i]));
            }

            for (X509Certificate cert : certs) {
                if (nowMillis < cert.getNotBefore().getTime()
                        || nowMillis > cert.getNotAfter().getTime()) {
                    return new VerificationResult(EXPIRED, "certificate expired");
                }
            }

            if (allowedEkus != null && allowedEkus.length > 0) {
                boolean found = false;
                for (X509Certificate cert : certs) {
                    List<String> ekus = cert.getExtendedKeyUsage();
                    if (ekus == null || ekus.isEmpty()) {
                        // 没有 EKU 视为不限制
                        found = true;
                        break;
                    }
                    for (String wanted : allowedEkus) {
                        if (ekus.contains(wanted)) {
                            found = true;
                            break;
                        }
                    }
                    if (found) {
                        break;
                    }
                }
                if (!found) {
                    return new VerificationResult(INVALID_EXTENSION, "missing required EKU");
                }
            }

            KeyStore keyStore = KeyStore.getInstance("AndroidCAStore");
            keyStore.load(null, null);
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(keyStore);

            X509TrustManager trustManager = null;
            for (TrustManager manager : tmf.getTrustManagers()) {
                if (manager instanceof X509TrustManager) {
                    trustManager = (X509TrustManager) manager;
                    break;
                }
            }
            if (trustManager == null) {
                return new VerificationResult(UNAVAILABLE, "no system trust manager");
            }

            // 主机名校验由 rustls 侧完成，这里只做链路信任校验
            trustManager.checkServerTrusted(certs, authType == null ? "RSA" : authType);

            return new VerificationResult(OK, null);
        } catch (CertificateExpiredException e) {
            return new VerificationResult(EXPIRED, e.getMessage());
        } catch (CertificateNotYetValidException e) {
            return new VerificationResult(EXPIRED, e.getMessage());
        } catch (CertificateException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CertificateRevokedException) {
                return new VerificationResult(REVOKED, e.getMessage());
            }
            String message = e.getMessage();
            if (message != null && message.toLowerCase().contains("expired")) {
                return new VerificationResult(EXPIRED, message);
            }
            return new VerificationResult(UNKNOWN_CERT, e.getMessage());
        } catch (Throwable e) {
            return new VerificationResult(UNKNOWN_CERT, String.valueOf(e.getMessage()));
        }
    }
}
