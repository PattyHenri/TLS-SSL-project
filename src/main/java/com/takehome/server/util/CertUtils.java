package com.takehome.server.util;

import java.security.cert.X509Certificate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CertUtils {
    private CertUtils() {}

    private static final Pattern CN = Pattern.compile("CN=([^,]+)");

    public static String extractCn(X509Certificate cert) {
        if (cert == null) return null;
        String dn = cert.getSubjectX500Principal().getName();
        Matcher m = CN.matcher(dn);
        return m.find() ? m.group(1).trim() : null;
    }
}
