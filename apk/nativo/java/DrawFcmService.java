package com.luma.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.luma.app.widget.DrawWidget;

import org.json.JSONObject;

import java.util.Map;

public class DrawFcmService extends FirebaseMessagingService {

    private static final String CHANNEL = "luma_avisos";

    @Override
    public void onMessageReceived(RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        String kind = d.get("kind");
        String title = d.get("title") != null ? d.get("title") : "Luma";
        String body = d.get("body") != null ? d.get("body") : "";

        if ("draw".equals(kind)) {
            saveThumb(d.get("thumb"));
            refreshDrawWidget();
        }
        if (!body.isEmpty()) showNotification(title, body);
    }

    private void saveThumb(String thumb) {
        if (thumb == null || thumb.isEmpty()) return;
        try {
            SharedPreferences p = getSharedPreferences("CapacitorStorage", MODE_PRIVATE);
            JSONObject json = new JSONObject(p.getString("luma_widget", "{}"));
            JSONObject draw = new JSONObject();
            draw.put("data", thumb);
            draw.put("ts", System.currentTimeMillis());
            json.put("draw", draw);
            p.edit().putString("luma_widget", json.toString()).apply();
        } catch (Exception e) {
            // si falla, el widget se actualiza al abrir la app
        }
    }

    private void refreshDrawWidget() {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(this, DrawWidget.class));
        if (ids != null && ids.length > 0) {
            Intent i = new Intent(this, DrawWidget.class);
            i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            sendBroadcast(i);
        }
    }

    private void showNotification(String title, String body) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                CHANNEL, "Avisos de Luma", NotificationManager.IMPORTANCE_DEFAULT);
            nm.createNotificationChannel(ch);
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent pi = PendingIntent.getActivity(this, 0, launch,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build();
        NotificationManagerCompat.from(this).notify((int) (System.currentTimeMillis() % 100000), n);
    }
}
