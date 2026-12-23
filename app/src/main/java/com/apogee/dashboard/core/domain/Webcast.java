package com.apogee.dashboard.core.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import io.nayuki.qrcodegen.QrCode;

/** A verified upstream field is mandatory. A URL or a priority number alone is insufficient. */
public final class Webcast {
    private Webcast() {}

    public static boolean allowed(boolean official, String url) {
        if (!official || url == null || url.length() > 500) return false;
        try {
            URI value = new URI(url);
            return "https".equalsIgnoreCase(value.getScheme()) && value.getHost() != null
                    && value.getHost().contains(".") && value.getRawUserInfo() == null
                    && value.getPort() != 0 && value.getPort() <= 65535
                    && !value.getRawAuthority().endsWith(":");
        } catch (URISyntaxException badUrl) {
            return false;
        }
    }

    /** Keep the provider URL byte-for-byte. Reject tracking parameters instead of rewriting them. */
    public static boolean eligible(boolean official,String url) {
        if (!allowed(official,url)) return false;
        URI uri = URI.create(url);
        String query = uri.getRawQuery();
        return uri.getPort()==-1 && uri.getRawFragment()==null
                && (query==null || query.matches("v=[A-Za-z0-9_-]{1,64}"));
    }

    public static QrCode encode(boolean official, String url) {
        if (!eligible(official, url)) return null;
        return QrCode.encodeBinary(url.getBytes(StandardCharsets.UTF_8), QrCode.Ecc.MEDIUM);
    }
}
