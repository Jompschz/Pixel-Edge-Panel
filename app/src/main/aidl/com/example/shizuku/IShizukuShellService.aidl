package com.example.shizuku;

interface IShizukuShellService {
    void destroy() = 16777114;
    boolean launchFreeform(String componentName) = 1;
    boolean launchBubbleExperimental(String componentName) = 2;
    String dumpActivityRecents() = 3;
    boolean switchToApp(String componentName) = 4;
    boolean forceStopApp(String packageName) = 5;
}
