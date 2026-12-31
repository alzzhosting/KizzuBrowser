package com.kizzubrowser;

public class AdBlockEngine {
    private static boolean nativeLoaded = false;

    private static final String[] FALLBACK_DOMAINS = {
        "doubleclick.net", "googlesyndication.com", "google-analytics.com",
        "adservice.google.com", "pagead2.googlesyndication.com", "ads.pubmatic.com",
        "popads.net", "propellerads.com", "adnxs.com", "taboola.com",
        "outbrain.com", "unityads.unity3d.com", "applovin.com", "facebook.com/tr"
    };

    static {
        try {
            System.loadLibrary("rust_adblock");
            System.loadLibrary("native-bridge");
            nativeLoaded = true;
        } catch (Throwable t) {
            nativeLoaded = false;
        }
    }

    private static native boolean isAdUrlNative(String url);

    public static boolean isAdUrl(String url) {
        if (url == null || url.isEmpty()) return false;
        if (nativeLoaded) {
            try {
                return isAdUrlNative(url);
            } catch (Throwable t) {
                nativeLoaded = false;
            }
        }
        String lower = url.toLowerCase();
        for (String domain : FALLBACK_DOMAINS) {
            if (lower.contains(domain)) {
                return true;
            }
        }
        return false;
    }
}
