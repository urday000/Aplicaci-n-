package com.luma.app;

import android.app.Activity;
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

    static void emitFrame(String base64) {
        if (instance == null) return;
        JSObject d = new JSObject();
        d.put("data", base64);
        instance.notifyListeners("frame", d);
    }

    static void emitStopped() {
        if (instance == null) return;
        instance.notifyListeners("stopped", new JSObject());
    }
}
