package com.neon.mapper;

interface IShell {
    void destroy() = 16777114;
    String run(String command) = 1;
    String tryDisplay(int width, int height, int density) = 2;
    void keepDisplay() = 3;
}
