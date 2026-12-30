package com.vividmove.platform;

/** Boundary for networking, config screens and loader-specific event registration. */
public interface PlatformBridge {
    String loaderName();
    void registerNetworking();
    void registerConfig();
}

