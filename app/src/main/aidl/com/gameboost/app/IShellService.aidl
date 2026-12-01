package com.gameboost.app;

interface IShellService {
    void destroy() = 16777114;
    String startSession(String pkg) = 1;
    String restore() = 2;
    String recover() = 3;
    String set(String key, String value) = 4;
    String get(String key) = 5;
    String action(String name) = 6;
    int fps() = 7;
}
