package com.whiskymaper.app;

interface IEngine {
    void destroy() = 16777114;
    String exec(String command) = 1;
    String start(String config, int width, int height) = 2;
    void stop() = 3;
    void press(int index, boolean down) = 4;
    int takeKey() = 5;
    void listen() = 6;
}
