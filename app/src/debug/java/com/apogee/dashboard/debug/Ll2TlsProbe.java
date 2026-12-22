package com.apogee.dashboard.debug;

import android.util.Log;
import com.apogee.dashboard.core.domain.TimeFormatter;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import javax.net.ssl.HttpsURLConnection;

/**
 * Debug-only opt-in HTTPS connectivity diagnostic for B00/B02A physical API 22 validation.
 * Enforces strict platform TLS certificate & hostname validation (fail closed, zero bypass).
 * Never compiled into release builds and never executed automatically on startup.
 */
public final class Ll2TlsProbe {
    private static final String TAG = "ApogeeTlsProbe";
    public static final String PROBE_URL =
            "https://ll.thespacedevs.com/2.3.0/launches/upcoming/?limit=1&mode=normal";
    private static final int CONNECT_TIMEOUT_MS = 8_000;
    private static final int READ_TIMEOUT_MS = 12_000;
    private static final int MAX_BODY_BYTES = 64 * 1024;

    public static final class Result {
        public final boolean tlsValidated;
        public final int httpCode;
        public final String tlsProtocol;
        public final String cipherSuite;
        public final String peerPrincipal;
        public final int bytesRead;
        public final long durationMs;
        public final String errorSummary;
        public final String clockUtc;

        public Result(
                boolean tlsValidated,
                int httpCode,
                String tlsProtocol,
                String cipherSuite,
                String peerPrincipal,
                int bytesRead,
                long durationMs,
                String errorSummary,
                String clockUtc) {
            this.tlsValidated = tlsValidated;
            this.httpCode = httpCode;
            this.tlsProtocol = tlsProtocol;
            this.cipherSuite = cipherSuite;
            this.peerPrincipal = peerPrincipal;
            this.bytesRead = bytesRead;
            this.durationMs = durationMs;
            this.errorSummary = errorSummary;
            this.clockUtc = clockUtc;
        }

        public String formatForDisplay() {
            StringBuilder sb = new StringBuilder();
            sb.append("Clock: ").append(clockUtc).append('\n');
            sb.append("URL: ").append(PROBE_URL).append('\n');
            if (tlsValidated) {
                sb.append("TLS: VALIDATED (").append(tlsProtocol).append(")\n");
                sb.append("Cipher: ").append(cipherSuite).append('\n');
                sb.append("Peer: ").append(peerPrincipal).append('\n');
                sb.append("HTTP: ").append(httpCode)
                        .append(" · ").append(bytesRead).append(" B · ")
                        .append(durationMs).append(" ms");
            } else {
                sb.append("TLS/HTTP: FAILED (").append(durationMs).append(" ms)\n");
                sb.append("Error: ").append(errorSummary);
            }
            return sb.toString();
        }
    }

    private Ll2TlsProbe() {
    }

    public static Result executeStrictProbe() {
        long startNs = System.nanoTime();
        String clockUtc = TimeFormatter.formatUtcDateTime(System.currentTimeMillis());
        HttpsURLConnection conn = null;
        try {
            URL url = new URL(PROBE_URL);
            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new IllegalArgumentException("HTTPS scheme required");
            }
            conn = (HttpsURLConnection) url.openConnection();
            // Explicitly rely on platform default SSLSocketFactory & HostnameVerifier (no bypass).
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "APOGEE-B02A-Probe/0.1");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);

            conn.connect();
            int httpCode = conn.getResponseCode();
            String cipher = conn.getCipherSuite();
            String peer = extractPeerSummary(conn);
            String protocol = "platform-TLS";
            int bytes = readBounded(httpCode >= 400 ? conn.getErrorStream() : conn.getInputStream());
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;

            Result result = new Result(
                    true, httpCode, protocol, cipher, peer, bytes, elapsedMs, null, clockUtc);
            Log.i(TAG, "LL2 TLS probe succeeded: HTTP " + httpCode + ", cipher=" + cipher
                    + ", bytes=" + bytes + ", elapsedMs=" + elapsedMs);
            return result;
        } catch (Exception ex) {
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            String err = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            Log.w(TAG, "LL2 TLS probe failed: " + err, ex);
            return new Result(false, -1, null, null, null, 0, elapsedMs, err, clockUtc);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String extractPeerSummary(HttpsURLConnection conn) {
        try {
            Certificate[] certs = conn.getServerCertificates();
            if (certs != null && certs.length > 0 && certs[0] instanceof X509Certificate) {
                X509Certificate leaf = (X509Certificate) certs[0];
                return leaf.getSubjectX500Principal().getName();
            }
        } catch (Exception ignored) {
        }
        return "verified";
    }

    private static int readBounded(InputStream stream) throws IOException {
        if (stream == null) {
            return 0;
        }
        byte[] buffer = new byte[4096];
        int total = 0;
        try {
            int read;
            while ((read = stream.read(buffer)) != -1) {
                total += read;
                if (total >= MAX_BODY_BYTES) {
                    break;
                }
            }
        } finally {
            stream.close();
        }
        return total;
    }
}
