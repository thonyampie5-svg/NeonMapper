package com.gameboost.app;

interface IShellService {
    void destroy() = 16777114;
    String startSession(String pkg, int hz, int scale, int saturation, String anim) = 1;
    String restore() = 2;
    String recover() = 3;
}
