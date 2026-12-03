package com.luma.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;

import androidx.core.app.NotificationCompat;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class ScreenShareService extends Service {

    private static final String CHANNEL_ID = "luma_screen";
    private static final int NOTIF_ID = 77;
    private static final long FRAME_INTERVAL_MS = 2000;

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private long lastFrame = 0;

    static void start(Context ctx, int resultCode, Intent data) {
        Intent i = new Intent(ctx, ScreenShareService.class);
        i.putExtra("resultCode", resultCode);
        i.putExtra("data", data);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    static void stop(Context ctx) {
        ctx.stopService(new Intent(ctx, ScreenShareService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        createChannel();
        Notification n = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Luma")
            .setContentText("Compartiendo tu pantalla")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIF_ID, n);
        }
        int code = intent.getIntExtra("resultCode", 0);
        Intent data = intent.getParcelableExtra("data");
        startCapture(code, data);
        return START_NOT_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "Compartir pantalla", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
    }

    private void startCapture(int code, Intent data) {
        MediaProjectionManager mpm =
            (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        projection = mpm.getMediaProjection(code, data);
        projection.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                ScreenSharePlugin.emitStopped();
                shutdown();
            }
        }, new Handler(Looper.getMainLooper()));

        DisplayMetrics m = getResources().getDisplayMetrics();
        int w = m.widthPixels / 2;
        int h = m.heightPixels / 2;
        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
        reader.setOnImageAvailableListener(r -> onFrame(r), new Handler(Looper.getMainLooper()));
        display = projection.createVirtualDisplay("LumaCapture", w, h, m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);
    }

    private void onFrame(ImageReader r) {
        Image img = null;
        try {
            img = r.acquireLatestImage();
            if (img == null) return;
            long now = System.currentTimeMillis();
            if (now - lastFrame < FRAME_INTERVAL_MS) return;
            lastFrame = now;
            Image.Plane plane = img.getPlanes()[0];
            int pixelStride = plane.getPixelStride();
            int rowPadding = plane.getRowStride() - pixelStride * img.getWidth();
            Bitmap bmp = Bitmap.createBitmap(
                img.getWidth() + rowPadding / pixelStride, img.getHeight(), Bitmap.Config.ARGB_8888);
            bmp.copyPixelsFromBuffer(plane.getBuffer());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, 50, out);
            bmp.recycle();
            ScreenSharePlugin.emitFrame(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP));
        } catch (Exception e) {
            // se ignora un cuadro suelto que falle
        } finally {
            if (img != null) img.close();
        }
    }

    private void shutdown() {
        if (display != null) display.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        display = null;
        reader = null;
        projection = null;
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        shutdown();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
