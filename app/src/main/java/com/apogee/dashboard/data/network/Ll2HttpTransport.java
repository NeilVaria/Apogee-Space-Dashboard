package com.apogee.dashboard.data.network;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;

/**
 * Strict platform HttpsURLConnection transport enforcing API_CONTRACTS.md caps:
 * HTTPS-only (app-level check for API 22), default cert & hostname validation (zero bypass),
 * connect 8s / read 12s / hard end-to-end 25s deadline across connect, headers and body reads,
 * no auto-redirects, and 2 MiB body cap.
 */
public final class Ll2HttpTransport implements HttpTransport {
    public static final int CONNECT_TIMEOUT_MS = 8_000;
    public static final int READ_TIMEOUT_MS = 12_000;
    public static final long TOTAL_DEADLINE_MS = 25_000L;
    public static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;

    interface ConnectionOpener {
        HttpURLConnection open(URL url) throws IOException;
    }

    private static final ConnectionOpener PLATFORM_HTTPS_OPENER = new ConnectionOpener() {
        @Override
        public HttpURLConnection open(URL url) throws IOException {
            // Explicitly rely on platform default SSLSocketFactory & HostnameVerifier (no TLS bypass).
            return (HttpsURLConnection) url.openConnection();
        }
    };

    private static final ScheduledThreadPoolExecutor DEADLINE_WATCHDOG = createWatchdogExecutor();

    private static ScheduledThreadPoolExecutor createWatchdogExecutor() {
        ScheduledThreadPoolExecutor exec = new ScheduledThreadPoolExecutor(1, new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "apogee-http-deadline");
                t.setDaemon(true);
                return t;
            }
        });
        // API 21+ (minSdk 22): purge cancelled deadline tasks immediately.
        exec.setRemoveOnCancelPolicy(true);
        return exec;
    }

    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final long totalDeadlineMs;
    private final ConnectionOpener connectionOpener;

    public Ll2HttpTransport() {
        this(CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS, TOTAL_DEADLINE_MS, PLATFORM_HTTPS_OPENER);
    }

    Ll2HttpTransport(
            int connectTimeoutMs,
            int readTimeoutMs,
            long totalDeadlineMs,
            ConnectionOpener connectionOpener) {
        this.connectTimeoutMs = Math.max(1, connectTimeoutMs);
        this.readTimeoutMs = Math.max(1, readTimeoutMs);
        this.totalDeadlineMs = Math.max(1L, totalDeadlineMs);
        this.connectionOpener = connectionOpener != null ? connectionOpener : PLATFORM_HTTPS_OPENER;
    }

    @Override
    public HttpResponse get(String urlString) throws TransportException {
        return request(urlString, null);
    }

    public HttpResponse request(String urlString, java.io.OutputStream media) throws TransportException {
        if (urlString == null || !urlString.toLowerCase(Locale.US).startsWith("https://")) {
            throw new TransportException(
                    TransportException.Kind.NON_HTTPS_URL,
                    "Only HTTPS URLs are permitted");
        }

        long startNs = System.nanoTime();
        long deadlineNs = startNs + TimeUnit.MILLISECONDS.toNanos(totalDeadlineMs);
        final AtomicBoolean deadlineExpired = new AtomicBoolean(false);
        final AtomicReference<InputStream> activeStreamRef = new AtomicReference<>();
        HttpURLConnection conn = null;
        ScheduledFuture<?> watchdog = null;

        try {
            URL url = new URL(urlString);
            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new TransportException(
                        TransportException.Kind.NON_HTTPS_URL,
                        "Non-HTTPS protocol rejected");
            }
            conn = connectionOpener.open(url);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", media == null ? "application/json" : "image/jpeg,image/png");
            conn.setRequestProperty("User-Agent", "APOGEE/0.1");
            conn.setConnectTimeout((int) Math.min(connectTimeoutMs, totalDeadlineMs));
            conn.setReadTimeout((int) Math.min(readTimeoutMs, totalDeadlineMs));
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);

            final HttpURLConnection activeConn = conn;
            watchdog = DEADLINE_WATCHDOG.schedule(new Runnable() {
                @Override
                public void run() {
                    deadlineExpired.set(true);
                    closeQuietly(activeStreamRef.get());
                    try {
                        activeConn.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }, totalDeadlineMs, TimeUnit.MILLISECONDS);

            conn.connect();
            checkDeadline(deadlineNs, deadlineExpired);

            int statusCode = conn.getResponseCode();
            String retryAfter = conn.getHeaderField("Retry-After");

            if (statusCode >= 400) {
                // Preserve HTTP error status and Retry-After header independently of error-body I/O
                // (truncated/slow/oversized error bodies must never discard an HTTP 429 cooldown).
                String errorBody = "";
                try {
                    InputStream errorStream = conn.getErrorStream();
                    activeStreamRef.set(errorStream);
                    if (errorStream != null && !deadlineExpired.get() && System.nanoTime() < deadlineNs) {
                        errorBody = readBoundedUtf8(errorStream, deadlineNs, deadlineExpired);
                    }
                } catch (IOException ignored) {
                    errorBody = "";
                }
                return new HttpResponse(statusCode, errorBody, retryAfter);
            }

            checkDeadline(deadlineNs, deadlineExpired);
            InputStream stream = conn.getInputStream();
            activeStreamRef.set(stream);
            checkDeadline(deadlineNs, deadlineExpired);

            if (media != null) {
                if (statusCode == 200) {
                    byte[] buffer = new byte[8192];
                    int count = 0;
                    int n;
                    while ((n = stream.read(buffer)) != -1) {
                        checkDeadline(deadlineNs, deadlineExpired);
                        count += n;
                        if (count > 4194304) throw new TransportException(
                                TransportException.Kind.OVERSIZED_BODY, "Image exceeds 4 MiB");
                        media.write(buffer,0,n);
                    }
                }
                checkDeadline(deadlineNs, deadlineExpired);
                return new HttpResponse(statusCode,"",retryAfter);
            }
            String body = readBoundedUtf8(stream, deadlineNs, deadlineExpired);
            checkDeadline(deadlineNs, deadlineExpired);
            return new HttpResponse(statusCode, body, retryAfter);
        } catch (TransportException ex) {
            throw ex;
        } catch (SSLException ex) {
            if (deadlineExpired.get() || System.nanoTime() >= deadlineNs) {
                throw deadlineTimeoutException(ex);
            }
            throw new TransportException(
                    TransportException.Kind.TLS_ERROR,
                    "TLS validation failed: " + ex.getMessage(),
                    ex);
        } catch (SocketTimeoutException ex) {
            if (deadlineExpired.get() || System.nanoTime() >= deadlineNs) {
                throw deadlineTimeoutException(ex);
            }
            throw new TransportException(
                    TransportException.Kind.TIMEOUT,
                    "Request timed out: " + ex.getMessage(),
                    ex);
        } catch (IOException ex) {
            if (deadlineExpired.get() || System.nanoTime() >= deadlineNs) {
                throw deadlineTimeoutException(ex);
            }
            throw new TransportException(
                    TransportException.Kind.IO_ERROR,
                    "Network error: " + ex.getMessage(),
                    ex);
        } finally {
            if (watchdog != null) {
                watchdog.cancel(false);
            }
            closeQuietly(activeStreamRef.getAndSet(null));
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private String readBoundedUtf8(
            InputStream stream, long deadlineNs, AtomicBoolean deadlineExpired) throws IOException {
        if (stream == null) {
            return "";
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        try {
            int n;
            while ((n = stream.read(buf)) != -1) {
                checkDeadline(deadlineNs, deadlineExpired);
                total += n;
                if (total > MAX_RESPONSE_BYTES) {
                    throw new TransportException(
                            TransportException.Kind.OVERSIZED_BODY,
                            "Response exceeded 2 MiB safety cap");
                }
                out.write(buf, 0, n);
            }
        } finally {
            closeQuietly(stream);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private void checkDeadline(long deadlineNs, AtomicBoolean deadlineExpired)
            throws TransportException {
        if (deadlineExpired.get() || System.nanoTime() >= deadlineNs) {
            throw deadlineTimeoutException(null);
        }
    }

    private TransportException deadlineTimeoutException(Throwable cause) {
        return new TransportException(
                TransportException.Kind.TIMEOUT,
                "Total request deadline (" + totalDeadlineMs + "ms) exceeded",
                cause);
    }

    private static void closeQuietly(InputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
    }
}
