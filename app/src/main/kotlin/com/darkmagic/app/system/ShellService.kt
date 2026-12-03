package com.darkmagic.app.system

import kotlin.system.exitProcess

/** Se ejecuta en un proceso con identidad "shell" creado por Shizuku. Sin intérprete: solo argumentos. */
class ShellService : IShell.Stub() {
    override fun run(command: Array<out String>): String = try {
        val process = ProcessBuilder(command.toList()).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText().trim()
        val code = process.waitFor()
        if (code == 0) "OK\n$output" else "ERROR $code\n$output"
    } catch (e: Exception) {
        "ERROR\n${e.message}"
    }

    override fun destroy() {
        exitProcess(0)
    }
}
