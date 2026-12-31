package com.kizzubrowser;

public class AdBlockEngine {
    static {
        System.loadLibrary("rust_adblock");
        System.loadLibrary("native-bridge");
    }

    public static native boolean isAdUrl(String url);
}
