package com.darkmagic.app.system;

interface IShell {
    String run(in String[] command) = 1;
    void destroy() = 16777114;
}
