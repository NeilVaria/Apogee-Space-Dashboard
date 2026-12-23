package com.apogee.dashboard.data.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

/**
 * B04 transport tests verifying HTTPS-only enforcement, hard end-to-end HTTP deadlines
 * across response headers and slow-drip body reads (P1-03), and preservation of HTTP 429
 * status + Retry-After independently of error-body read failures (P1-04).
 */
public final class Ll2HttpTransportTest {
    @Test public void binaryDownloadStopsAtFourMiB() throws Exception {
        Ll2HttpTransport transport = new Ll2HttpTransport(1000,1000,3000,url -> new HttpURLConnection(url) {
            @Override public void connect() {}
            @Override public void disconnect() {}
            @Override public boolean usingProxy() { return false; }
            @Override public int getResponseCode() { return 200; }
            @Override public InputStream getInputStream() {
                return new java.io.ByteArrayInputStream(new byte[4194305]);
            }
        });
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try {
            transport.request("https://example.org/image",bytes);
            fail("Expected oversized image rejection");
        } catch (HttpTransport.TransportException expected) {
            assertEquals(HttpTransport.TransportException.Kind.OVERSIZED_BODY,expected.kind);
            assertEquals(4194304,bytes.size());
        }
    }


    @Test
    public void rejectsNonHttpsUrlBeforeOpeningConnection() {
        Ll2HttpTransport transport = new Ll2HttpTransport(
                1_000, 1_000, 2_000L, new Ll2HttpTransport.ConnectionOpener() {
                    @Override
                    public HttpURLConnection open(URL url) {
                        throw new AssertionError("Should not open connection for non-HTTPS URL");
                    }
                });
        try {
            transport.get("http://ll.thespacedevs.com/2.3.0/launches/upcoming/");
            fail("Expected NON_HTTPS_URL TransportException");
        } catch (HttpTransport.TransportException ex) {
            assertEquals(HttpTransport.TransportException.Kind.NON_HTTPS_URL, ex.kind);
        }
    }

    @Test
    public void enforcesTotalDeadlineWhenServerStallsResponseHeaders() throws Exception {
        try (final ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Thread serverThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (Socket socket = server.accept()) {
                        drainHttpRequestHeaders(socket);
                        // Stall headers for 3s (longer than 350ms total deadline)
                        Thread.sleep(3_000L);
                    } catch (Exception ignored) {
                    }
                }
            });
            serverThread.setDaemon(true);
            serverThread.start();

            final int port = server.getLocalPort();
            Ll2HttpTransport transport = new Ll2HttpTransport(
                    2_000, 5_000, 350L, new Ll2HttpTransport.ConnectionOpener() {
                        @Override
                        public HttpURLConnection open(URL url) throws IOException {
                            return (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/slow-headers")
                                    .openConnection();
                        }
                    });

            long started = System.nanoTime();
            try {
                transport.get("https://localhost/slow-headers");
                fail("Expected TIMEOUT TransportException");
            } catch (HttpTransport.TransportException ex) {
                long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
                assertEquals(HttpTransport.TransportException.Kind.TIMEOUT, ex.kind);
                assertTrue("Expected deadline abort well before 5s read timeout; got " + elapsedMs + "ms",
                        elapsedMs < 2_000L);
            }
        }
    }

    @Test
    public void enforcesTotalDeadlineDuringSlowDripBodyReads() throws Exception {
        try (final ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Thread serverThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (Socket socket = server.accept()) {
                        drainHttpRequestHeaders(socket);
                        OutputStream out = socket.getOutputStream();
                        byte[] header = ("HTTP/1.1 200 OK\r\n"
                                + "Content-Type: application/json\r\n"
                                + "Content-Length: 50\r\n"
                                + "Connection: close\r\n\r\n")
                                .getBytes(StandardCharsets.US_ASCII);
                        out.write(header);
                        out.flush();
                        // Dribble 1 byte every 100ms (each chunk well within 2s readTimeout, total 5s > 350ms deadline)
                        for (int i = 0; i < 50; i++) {
                            Thread.sleep(100L);
                            out.write(' ');
                            out.flush();
                        }
                    } catch (Exception ignored) {
                    }
                }
            });
            serverThread.setDaemon(true);
            serverThread.start();

            final int port = server.getLocalPort();
            Ll2HttpTransport transport = new Ll2HttpTransport(
                    2_000, 2_000, 350L, new Ll2HttpTransport.ConnectionOpener() {
                        @Override
                        public HttpURLConnection open(URL url) throws IOException {
                            return (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/slow-body")
                                    .openConnection();
                        }
                    });

            long started = System.nanoTime();
            try {
                transport.get("https://localhost/slow-body");
                fail("Expected TIMEOUT TransportException");
            } catch (HttpTransport.TransportException ex) {
                long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
                assertEquals(HttpTransport.TransportException.Kind.TIMEOUT, ex.kind);
                assertTrue("Expected total deadline abort well before 5s drip; got " + elapsedMs + "ms",
                        elapsedMs < 2_000L);
            }
        }
    }

    @Test
    public void preservesHttp429StatusAndRetryAfterWhenErrorBodyIsTruncated() throws Exception {
        // 1. Real loopback TCP server sending HTTP 429 + 48h Retry-After + truncated chunked body
        try (final ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Thread serverThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (Socket socket = server.accept()) {
                        // Drain client request headers first to prevent TCP RST on Windows loopback close.
                        drainHttpRequestHeaders(socket);
                        OutputStream out = socket.getOutputStream();
                        byte[] response = ("HTTP/1.1 429 Too Many Requests\r\n"
                                + "Retry-After: 172800\r\n"
                                + "Transfer-Encoding: chunked\r\n"
                                + "Connection: close\r\n\r\n"
                                + "FF\r\npartial-truncated-body")
                                .getBytes(StandardCharsets.US_ASCII);
                        out.write(response);
                        out.flush();
                        socket.shutdownOutput();
                    } catch (Exception ignored) {
                    }
                }
            });
            serverThread.setDaemon(true);
            serverThread.start();

            final int port = server.getLocalPort();
            Ll2HttpTransport transport = new Ll2HttpTransport(
                    2_000, 2_000, 5_000L, new Ll2HttpTransport.ConnectionOpener() {
                        @Override
                        public HttpURLConnection open(URL url) throws IOException {
                            return (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/429-truncated")
                                    .openConnection();
                        }
                    });

            HttpTransport.HttpResponse response = transport.get("https://localhost/429-truncated");
            assertEquals(429, response.statusCode);
            assertEquals("172800", response.retryAfterHeader);
        }

        // 2. Direct error-stream IOException simulation: status 429 and Retry-After still preserved
        Ll2HttpTransport failingStreamTransport = new Ll2HttpTransport(
                2_000, 2_000, 5_000L, new Ll2HttpTransport.ConnectionOpener() {
                    @Override
                    public HttpURLConnection open(URL url) {
                        return new HttpURLConnection(url) {
                            @Override
                            public void disconnect() {
                            }

                            @Override
                            public boolean usingProxy() {
                                return false;
                            }

                            @Override
                            public void connect() {
                            }

                            @Override
                            public int getResponseCode() {
                                return 429;
                            }

                            @Override
                            public String getHeaderField(String name) {
                                return "Retry-After".equalsIgnoreCase(name) ? "172800" : null;
                            }

                            @Override
                            public InputStream getErrorStream() {
                                return new InputStream() {
                                    @Override
                                    public int read() throws IOException {
                                        throw new IOException("truncated");
                                    }
                                };
                            }
                        };
                    }
                });

        HttpTransport.HttpResponse directResp = failingStreamTransport.get("https://localhost/429-ioerror");
        assertEquals(429, directResp.statusCode);
        assertEquals("172800", directResp.retryAfterHeader);
    }

    private static void drainHttpRequestHeaders(Socket socket) throws IOException {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
        String line;
        while ((line = reader.readLine()) != null && !line.isEmpty()) {
            // Drain request headers cleanly
        }
    }
}
