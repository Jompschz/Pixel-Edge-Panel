package com.example.shizuku;

interface IShizukuShellService {
    void destroy() = 16777114;
    boolean launchFreeform(String componentName) = 1;
    boolean launchBubbleExperimental(String componentName) = 2;
}
