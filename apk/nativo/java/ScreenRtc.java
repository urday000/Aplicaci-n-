package com.luma.app;

import android.content.Context;

import org.webrtc.PeerConnectionFactory;

public class ScreenRtc {

    private static boolean initialized = false;

    static void init(Context ctx) {
        if (initialized) return;
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(ctx).createInitializationOptions());
        initialized = true;
    }

    // Prueba mínima: crea y libera una fábrica de WebRTC para confirmar que la librería funciona
    static boolean selfTest(Context ctx) {
        init(ctx);
        PeerConnectionFactory f = PeerConnectionFactory.builder().createPeerConnectionFactory();
        f.dispose();
        return true;
    }
}
