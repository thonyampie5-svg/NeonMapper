package com.redmacro.space

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().take(8)

enum class StepType(val label: String) {
    TAP("Toque"), LONG("Pulsación larga"), SWIPE("Deslizar"), WAIT("Esperar")
}

class Step(
    var type: StepType = StepType.TAP,
    var x: Int = 0, var y: Int = 0, var x2: Int = 0, var y2: Int = 0, var ms: Long = 50
) {
    fun toJson(): JSONObject = JSONObject().put("t", type.name).put("x", x).put("y", y)
        .put("x2", x2).put("y2", y2).put("ms", ms)

    companion object {
        fun from(o: JSONObject) = Step(
            StepType.valueOf(o.optString("t", "TAP")), o.optInt("x"), o.optInt("y"),
            o.optInt("x2"), o.optInt("y2"), o.optLong("ms", 50)
        )

        fun default(t: StepType): Step = Step(
            t, ms = when (t) {
                StepType.TAP -> 50L
                StepType.LONG -> 600L
                StepType.SWIPE -> 300L
                StepType.WAIT -> 500L
            }
        )
    }
}

class Macro(
    var id: String = newId(),
    var name: String = "Macro",
    var repeat: Int = 1,
    val steps: MutableList<Step> = mutableListOf()
) {
    fun toJson(): JSONObject {
        val a = JSONArray()
        steps.forEach { a.put(it.toJson()) }
        return JSONObject().put("id", id).put("name", name).put("repeat", repeat).put("steps", a)
    }

    companion object {
        fun from(o: JSONObject): Macro {
            val m = Macro(o.getString("id"), o.optString("name"), o.optInt("repeat", 1))
            val a = o.optJSONArray("steps")
            if (a != null) for (i in 0 until a.length()) m.steps.add(Step.from(a.getJSONObject(i)))
            return m
        }
    }
}

class FloatBtn(
    var id: String = newId(), var name: String = "B", var macroId: String = "",
    var x: Int = 200, var y: Int = 200, var size: Int = 56, var color: Int = 0xFFFF1E2D.toInt()
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("macro", macroId)
        .put("x", x).put("y", y).put("size", size).put("color", color)

    companion object {
        fun from(o: JSONObject) = FloatBtn(
            o.getString("id"), o.optString("name"), o.optString("macro"),
            o.optInt("x"), o.optInt("y"), o.optInt("size", 56), o.optInt("color", 0xFFFF1E2D.toInt())
        )
    }
}

enum class ActKind(val label: String) {
    TAP("Tocar una coordenada"), MATCH("Tocar donde se detectó"), MACRO("Ejecutar macro")
}

class TAction(var kind: ActKind = ActKind.TAP, var x: Int = 0, var y: Int = 0, var macroId: String = "") {
    fun toJson(): JSONObject = JSONObject().put("k", kind.name).put("x", x).put("y", y).put("m", macroId)

    companion object {
        fun from(o: JSONObject) = TAction(
            ActKind.valueOf(o.optString("k", "TAP")), o.optInt("x"), o.optInt("y"), o.optString("m")
        )
    }
}

class Trigger(
    var id: String = newId(), var name: String = "Disparador", var enabled: Boolean = true,
    var accuracy: Int = 85, var interval: Int = 2,
    val actions: MutableList<TAction> = mutableListOf()
) {
    fun toJson(): JSONObject {
        val a = JSONArray()
        actions.forEach { a.put(it.toJson()) }
        return JSONObject().put("id", id).put("name", name).put("on", enabled)
            .put("acc", accuracy).put("int", interval).put("actions", a)
    }

    companion object {
        fun from(o: JSONObject): Trigger {
            val t = Trigger(
                o.getString("id"), o.optString("name"), o.optBoolean("on", true),
                o.optInt("acc", 85), o.optInt("int", 2)
            )
            val a = o.optJSONArray("actions")
            if (a != null) for (i in 0 until a.length()) t.actions.add(TAction.from(a.getJSONObject(i)))
            return t
        }
    }
}
