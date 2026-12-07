package com.luma.app.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.View;
import android.widget.RemoteViews;

import com.luma.app.R;

import org.json.JSONObject;

public class DrawWidget extends AppWidgetProvider {

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject json = WidgetData.read(ctx);
        JSONObject draw = json == null ? null : json.optJSONObject("draw");
        Bitmap bmp = null;
        if (draw != null && System.currentTimeMillis() - draw.optLong("ts", 0) < DAY_MS) {
            try {
                byte[] bytes = Base64.decode(draw.optString("data", ""), Base64.DEFAULT);
                bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    int w = bmp.getWidth();
                    int h = bmp.getHeight();
                    float k = Math.min(240f / w, 240f / h);
                    if (k < 1f) {
                        bmp = Bitmap.createScaledBitmap(bmp, Math.round(w * k), Math.round(h * k), true);
                    }
                }
            } catch (Exception e) {
                bmp = null;
            }
        }
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_draw);
            if (bmp != null) {
                v.setImageViewBitmap(R.id.wDraw, bmp);
                v.setViewVisibility(R.id.wDraw, View.VISIBLE);
                v.setViewVisibility(R.id.wMsg, View.GONE);
            } else {
                v.setViewVisibility(R.id.wDraw, View.GONE);
                v.setViewVisibility(R.id.wMsg, View.VISIBLE);
            }
            mgr.updateAppWidget(id, v);
        }
    }
}
