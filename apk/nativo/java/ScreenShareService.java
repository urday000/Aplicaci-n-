package com.luma.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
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
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;

import androidx.core.app.NotificationCompat;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class ScreenShareService extends Service {

    private static final String CHANNEL_ID = "luma_screen";
    private static final int NOTIF_ID = 77;
    private static final String ACTION_STOP = "com.luma.app.STOP_CAPTURE";
    private static final long FRAME_INTERVAL_MS = 2000;

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private DisplayManager displayManager;
    private HandlerThread frameThread;
    private Handler frameHandler;
    private int curW = 0;
    private int curH = 0;
    private long lastFrame = 0;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final DisplayManager.DisplayListener rotationListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int id) {}

        @Override
        public void onDisplayRemoved(int id) {}

        @Override
        public void onDisplayChanged(int id) {
            if (id == Display.DEFAULT_DISPLAY && projection != null) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (projection != null) recreateDisplay();
                    }
                });
            }
        }
    };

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
        if (ACTION_STOP.equals(intent.getAction())) {
            shutdown();
            return START_NOT_STICKY;
        }
        createChannel();

        Intent stopIntent = new Intent(this, ScreenShareService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Luma")
            .setContentText("Compartiendo tu pantalla")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", stopPi)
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
        }, main);

        frameThread = new HandlerThread("LumaFrames");
        frameThread.start();
        frameHandler = new Handler(frameThread.getLooper());

        displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        displayManager.registerDisplayListener(rotationListener, main);
        createDisplay();
    }

    private DisplayMetrics screenMetrics() {
        DisplayMetrics m = new DisplayMetrics();
        ((WindowManager) getSystemService(Context.WINDOW_SERVICE))
            .getDefaultDisplay().getRealMetrics(m);
        return m;
    }

    private void createDisplay() {
        DisplayMetrics m = screenMetrics();
        curW = m.widthPixels / 2;
        curH = m.heightPixels / 2;
        reader = ImageReader.newInstance(curW, curH, PixelFormat.RGBA_8888, 2);
        reader.setOnImageAvailableListener(r -> onFrame(r), frameHandler);
        display = projection.createVirtualDisplay("LumaCapture", curW, curH, m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);
    }

    private void recreateDisplay() {
        DisplayMetrics m = screenMetrics();
        int w = m.widthPixels / 2;
        int h = m.heightPixels / 2;
        if (w == curW && h == curH) return;
        releaseDisplay();
        createDisplay();
    }

    private void releaseDisplay() {
        if (display != null) display.release();
        if (reader != null) reader.close();
        display = null;
        reader = null;
    }

    // Se ejecuta en el hilo de fondo: no traba la pantalla del celular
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
            final String b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            main.post(new Runnable() {
                @Override
                public void run() {
                    ScreenSharePlugin.emitFrame(b64);
                }
            });
        } catch (Exception e) {
            // se ignora un cuadro suelto que falle
        } finally {
            if (img != null) img.close();
        }
    }

    private void shutdown() {
        releaseDisplay();
        if (displayManager != null) {
            try {
                displayManager.unregisterDisplayListener(rotationListener);
            } catch (Exception e) {
                // ya estaba desregistrado
            }
        }
        if (projection != null) projection.stop();
        projection = null;
        if (frameThread != null) frameThread.quitSafely();
        frameThread = null;
        frameHandler = null;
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
