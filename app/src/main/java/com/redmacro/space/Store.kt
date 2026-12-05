package com.redmacro.space

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

object Store {
    lateinit var sp: SharedPreferences
    private lateinit var appCtx: Context
    private var loaded = false

    val macros = CopyOnWriteArrayList<Macro>()
    val buttons = CopyOnWriteArrayList<FloatBtn>()
    val triggers = CopyOnWriteArrayList<Trigger>()

    @Synchronized
    fun init(c: Context) {
        if (loaded) return
        appCtx = c.applicationContext
        sp = appCtx.getSharedPreferences("rm", Context.MODE_PRIVATE)
        try {
            val m = JSONArray(sp.getString("macros", "[]"))
            for (i in 0 until m.length()) macros.add(Macro.from(m.getJSONObject(i)))
            val b = JSONArray(sp.getString("buttons", "[]"))
            for (i in 0 until b.length()) buttons.add(FloatBtn.from(b.getJSONObject(i)))
            val t = JSONArray(sp.getString("triggers", "[]"))
            for (i in 0 until t.length()) triggers.add(Trigger.from(t.getJSONObject(i)))
        } catch (_: Throwable) {
        }
        loaded = true
    }

    @Synchronized
    fun save() {
        val m = JSONArray(); macros.forEach { m.put(it.toJson()) }
        val b = JSONArray(); buttons.forEach { b.put(it.toJson()) }
        val t = JSONArray(); triggers.forEach { t.put(it.toJson()) }
        sp.edit().putString("macros", m.toString()).putString("buttons", b.toString())
            .putString("triggers", t.toString()).apply()
    }

    fun tplFile(id: String) = File(appCtx.filesDir, "tpl_$id.png")
    fun macro(id: String): Macro? = macros.firstOrNull { it.id == id }
}
