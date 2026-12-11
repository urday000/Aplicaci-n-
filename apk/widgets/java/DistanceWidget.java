package com.luma.app.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

import com.luma.app.R;

import org.json.JSONObject;

public class DistanceWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject json = WidgetData.read(ctx);
        String big = WidgetData.text(json, "distance", "\u2014");
        // Si no hay distancia, no se muestra ningún mensaje
        String small = big.equals("\u2014") ? "" : WidgetData.text(json, "distanceSmall", "");
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_distance);
            v.setTextViewText(R.id.wDist, big);
            v.setTextViewText(R.id.wSmall, small);
            mgr.updateAppWidget(id, v);
        }
    }
}
