package com.luma.app.widget;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class WidgetData {

    static JSONObject read(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE);
        String raw = p.getString("luma_widget", null);
        if (raw == null) return null;
        try {
            return new JSONObject(raw);
        } catch (Exception e) {
            return null;
        }
    }

    // Suma los días que pasaron desde que la app guardó el dato
    static String daysNow(JSONObject j) {
        if (j.isNull("days")) return "\u2014";
        int base = j.optInt("days", 0);
        String asOf = j.optString("asOf", "");
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            long diff = f.parse(f.format(new Date())).getTime() - f.parse(asOf).getTime();
            long extra = Math.round(diff / 86400000.0);
            return String.valueOf(Math.max(0, base + extra));
        } catch (Exception e) {
            return String.valueOf(base);
        }
    }

    static String text(JSONObject j, String key, String def) {
        return j == null ? def : j.optString(key, def);
    }
}
