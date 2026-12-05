package com.darkcat.app;

interface IWmService {
    void destroy() = 16777114;
    String readSize() = 1;
    String apply(int width, int height, int revertSeconds, boolean fit) = 2;
    void confirm() = 3;
    String reset() = 4;
    String exec(String action, String arg) = 5;
}
