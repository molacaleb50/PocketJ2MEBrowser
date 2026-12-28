package com.pocketj2me.browser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;
import javax.microedition.lcdui.Image;

/**
 * Threaded HTTP/HTTPS client with redirect handling, optional gateway routing
 * (for modern TLS sites), and safe image downloading for MIDP-2.0.
 */
public final class NetworkClient {
    public static final String DEFAULT_USER_AGENT = "PocketJ2ME/1.0 (MIDP-2.0; CLDC-1.1; Android J2ME Touch)";
    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_HTML_BYTES = 524288;
    private static final int MAX_IMAGE_BYTES = 524288;

    private String gatewayBaseUrl;
    private boolean useGateway;
    private volatile boolean cancelled;

    public NetworkClient(String gatewayBaseUrl, boolean useGateway) {
        this.gatewayBaseUrl = gatewayBaseUrl == null ? "" : gatewayBaseUrl.trim();
        this.useGateway = useGateway;
    }

    public void setGateway(String gatewayBaseUrl, boolean useGateway) {
        this.gatewayBaseUrl = gatewayBaseUrl == null ? "" : gatewayBaseUrl.trim();
        this.useGateway = useGateway;
    }

    public void cancel() {
        this.cancelled = true;
    }

    public void resetCancel() {
        this.cancelled = false;
    }

    public String buildRequestUrl(String targetUrl) {
        if (useGateway && gatewayBaseUrl.length() > 0 && targetUrl.indexOf("/api/j2me-gateway") == -1) {
            String base = gatewayBaseUrl.endsWith("/")
                    ? gatewayBaseUrl.substring(0, gatewayBaseUrl.length() - 1)
                    : gatewayBaseUrl;
            return base + "/api/j2me-gateway?url=" + urlEncode(targetUrl);
        }
        return targetUrl;
    }

    public String fetchHtml(String rawUrl) throws IOException {
        resetCancel();
        String currentUrl = buildRequestUrl(rawUrl);
        for (int hop = 0; hop < MAX_REDIRECTS; hop++) {
            if (cancelled) {
                throw new IOException("Request cancelled");
            }
            HttpConnection conn = null;
            InputStream in = null;
            try {
                conn = (HttpConnection) Connector.open(currentUrl, Connector.READ, true);
                conn.setRequestMethod(HttpConnection.GET);
                conn.setRequestProperty("User-Agent", DEFAULT_USER_AGENT);
                conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.5");
                conn.setRequestProperty("Connection", "close");

                int code = conn.getResponseCode();
                if (code == HttpConnection.HTTP_MOVED_PERM
                        || code == HttpConnection.HTTP_MOVED_TEMP
                        || code == HttpConnection.HTTP_SEE_OTHER
                        || code == 307
                        || code == 308) {
                    String next = conn.getHeaderField("Location");
                    if (next == null || next.length() == 0) {
                        throw new IOException("Redirect without Location header");
                    }
                    currentUrl = HtmlParser.resolveUrl(currentUrl, next);
                    continue;
                }

                if (code >= 400) {
                    throw new IOException("HTTP " + code + ": " + conn.getResponseMessage());
                }

                in = conn.openInputStream();
                byte[] data = readBytesCapped(in, MAX_HTML_BYTES);
                return new String(data, "UTF-8");
            } finally {
                closeQuietly(in);
                closeQuietly(conn);
            }
        }
        throw new IOException("Too many redirects");
    }

    public Image fetchImage(String rawUrl) {
        if (cancelled) {
            return null;
        }
        HttpConnection conn = null;
        InputStream in = null;
        try {
            String requestUrl = rawUrl;
            if (useGateway && gatewayBaseUrl.length() > 0 && rawUrl.indexOf("/api/image") == -1) {
                String base = gatewayBaseUrl.endsWith("/")
                        ? gatewayBaseUrl.substring(0, gatewayBaseUrl.length() - 1)
                        : gatewayBaseUrl;
                requestUrl = base + "/api/image?url=" + urlEncode(rawUrl);
            }
            conn = (HttpConnection) Connector.open(requestUrl, Connector.READ, true);
            conn.setRequestMethod(HttpConnection.GET);
            conn.setRequestProperty("User-Agent", DEFAULT_USER_AGENT);
            conn.setRequestProperty("Connection", "close");
            if (conn.getResponseCode() != HttpConnection.HTTP_OK) {
                return null;
            }
            in = conn.openInputStream();
            byte[] data = readBytesCapped(in, MAX_IMAGE_BYTES);
            if (data.length == 0) {
                return null;
            }
            return Image.createImage(data, 0, data.length);
        } catch (Throwable t) {
            return null;
        } finally {
            closeQuietly(in);
            closeQuietly(conn);
        }
    }

    private byte[] readBytesCapped(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[2048];
        int total = 0;
        int n;
        while ((n = in.read(buffer)) != -1) {
            if (cancelled) {
                break;
            }
            int toWrite = n;
            if (total + n > limit) {
                toWrite = limit - total;
            }
            if (toWrite > 0) {
                out.write(buffer, 0, toWrite);
                total += toWrite;
            }
            if (total >= limit) {
                break;
            }
        }
        return out.toByteArray();
    }

    private void closeQuietly(InputStream in) {
        if (in != null) {
            try { in.close(); } catch (IOException ignored) {}
        }
    }

    private void closeQuietly(HttpConnection conn) {
        if (conn != null) {
            try { conn.close(); } catch (IOException ignored) {}
        }
    }

    public static String urlEncode(String s) {
        StringBuffer out = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.' || c == '~') {
                out.append(c);
            } else {
                String hex = Integer.toHexString(c & 0xFF).toUpperCase();
                out.append('%');
                if (hex.length() < 2) {
                    out.append('0');
                }
                out.append(hex);
            }
        }
        return out.toString();
    }
}







