package com.luma.app;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.luma.app.widget.CounterWidget;
import com.luma.app.widget.DistanceWidget;
import com.luma.app.widget.DrawWidget;

@CapacitorPlugin(name = "ScreenShare")
public class ScreenSharePlugin extends Plugin {

    static ScreenSharePlugin instance;

    @Override
    public void load() {
        instance = this;
    }

    @PluginMethod
    public void requestCapture(PluginCall call) {
        MediaProjectionManager mpm =
            (MediaProjectionManager) getContext().getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        Intent intent = mpm.createScreenCaptureIntent();
        startActivityForResult(call, intent, "captureResult");
    }

    @ActivityCallback
    private void captureResult(PluginCall call, ActivityResult result) {
        boolean granted = result.getResultCode() == Activity.RESULT_OK;
        if (granted) {
            ScreenShareService.start(getContext(), result.getResultCode(), result.getData());
        }
        JSObject ret = new JSObject();
        ret.put("granted", granted);
        call.resolve(ret);
    }

    @PluginMethod
    public void stopCapture(PluginCall call) {
        ScreenShareService.stop(getContext());
        call.resolve();
    }

    // La computadora responde con su SDP
    @PluginMethod
    public void rtcAnswer(PluginCall call) {
        ScreenRtc.setAnswer(call.getString("sdp"));
        call.resolve();
    }

    // Candidatos de red de la computadora
    @PluginMethod
    public void rtcRemoteIce(PluginCall call) {
        ScreenRtc.addRemoteIce(call.getString("candidate"), call.getString("mid"), call.getInt("idx", 0));
        call.resolve();
    }

    @PluginMethod
    public void rtcTest(PluginCall call) {
        try {
            boolean ok = ScreenRtc.selfTest(getContext());
            JSObject ret = new JSObject();
            ret.put("ok", ok);
            call.resolve(ret);
        } catch (Exception e) {
            call.reject("WebRTC no cargó: " + e.getMessage());
        }
    }

    @PluginMethod
    public void refreshWidgets(PluginCall call) {
        Context c = getContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        Class<?>[] providers = new Class<?>[] { CounterWidget.class, DistanceWidget.class, DrawWidget.class };
        for (Class<?> k : providers) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(c, k));
            if (ids != null && ids.length > 0) {
                Intent i = new Intent(c, k);
                i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
                c.sendBroadcast(i);
            }
        }
        call.resolve();
    }

    static void emit(String name, JSObject d) {
        if (instance == null) return;
        instance.notifyListeners(name, d);
    }

    static void emitStopped() {
        if (instance == null) return;
        instance.notifyListeners("stopped", new JSObject());
    }
}
