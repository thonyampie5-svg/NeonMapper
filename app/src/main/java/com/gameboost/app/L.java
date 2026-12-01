package com.gameboost.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

/** Preferencias e idioma (0 espanol, 1 ingles, 2 portugues). */
final class L {
    static int lang = 0;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("gameboost", Context.MODE_PRIVATE);
    }

    static void load(Context c) {
        String system = Locale.getDefault().getLanguage();
        int auto = system.equals("es") ? 0 : system.equals("pt") ? 2 : 1;
        lang = prefs(c).getInt("lang", auto);
    }

    static String t(String es, String en, String pt) {
        return lang == 1 ? en : lang == 2 ? pt : es;
    }

    /** Traduce los mensajes que devuelve el servicio de Shizuku. */
    static String msg(String s) {
        return s.replace("No disponible:", t("No disponible:", "Not available:", "Indisponivel:"))
                .replace("Todo restaurado", t("Todo restaurado", "Everything restored", "Tudo restaurado"))
                .replace("No hay cambios pendientes", t("No hay cambios pendientes", "No pending changes", "Sem alteracoes pendentes"))
                .replace("Apps en segundo plano cerradas", t("Apps en segundo plano cerradas", "Background apps closed", "Apps em segundo plano fechados"))
                .replace("Captura guardada en Pictures", t("Captura guardada en Pictures", "Screenshot saved to Pictures", "Captura salva em Pictures"))
                .replace("No se pudo capturar", t("No se pudo capturar", "Screenshot failed", "Falha na captura"));
    }
}
