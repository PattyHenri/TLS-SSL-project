package com.takehome.server.util;

import java.util.regex.Pattern;

public final class EmailUtils {
    private EmailUtils() {}
    private static final Pattern P =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public static boolean isEmail(String s) {
        return s != null && P.matcher(s).matches();
    }
}
