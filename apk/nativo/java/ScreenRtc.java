package com.luma.app;

import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjection;

import com.getcapacitor.JSObject;

import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpParameters;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpSender;
import org.webrtc.ScreenCapturerAndroid;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ScreenRtc {

    private static Context appCtx;
    private static boolean initialized = false;
    private static EglBase egl;
    private static PeerConnectionFactory factory;
    private static ScreenCapturerAndroid capturer;
    private static SurfaceTextureHelper helper;
    private static VideoSource source;
    private static VideoTrack track;
    private static PeerConnection pc;

    static void init(Context ctx) {
        if (initialized) return;
        appCtx = ctx.getApplicationContext();
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appCtx).createInitializationOptions());
        egl = EglBase.create();
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(), true, true))
            .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext()))
            .createPeerConnectionFactory();
        initialized = true;
    }

    static boolean selfTest(Context ctx) {
        init(ctx);
        return factory != null;
    }

    private static final int MAX_SIDE = 1280;
    private static final int FPS = 15;

    // Reduce el tamaño para que el celular no se sobrecargue y mantiene la proporción
    static int[] fit(int w, int h) {
        float k = Math.min(1f, (float) MAX_SIDE / Math.max(w, h));
        int fw = Math.max(2, Math.round(w * k) & ~1);
        int fh = Math.max(2, Math.round(h * k) & ~1);
        return new int[] { fw, fh };
    }

    // Se llama cuando el celular gira
    static void resize(int w, int h) {
        if (capturer == null) return;
        int[] d = fit(w, h);
        capturer.changeCaptureFormat(d[0], d[1], FPS);
    }

    static void start(Context ctx, Intent data, int width, int height) throws Exception {
        init(ctx);
        stop();

        capturer = new ScreenCapturerAndroid(data, new MediaProjection.Callback() {
            @Override
            public void onStop() {
                ScreenSharePlugin.emitStopped();
                ScreenShareService.stop(appCtx);
            }
        });
        helper = SurfaceTextureHelper.create("LumaCapture", egl.getEglBaseContext());
        source = factory.createVideoSource(true);
        capturer.initialize(helper, appCtx, source.getCapturerObserver());
        int[] d = fit(width, height);
        capturer.startCapture(d[0], d[1], FPS);
        track = factory.createVideoTrack("pantalla", source);

        List<PeerConnection.IceServer> ice = new ArrayList<>();
        ice.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
        PeerConnection.RTCConfiguration cfg = new PeerConnection.RTCConfiguration(ice);
        pc = factory.createPeerConnection(cfg, new Observer());
        RtpSender sender = pc.addTrack(track, Collections.singletonList("luma"));
        // Si la red baja, prioriza que el video no se congele: baja un poco la resolución en vez de trabarse
        RtpParameters params = sender.getParameters();
        params.degradationPreference = RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE;
        if (!params.encodings.isEmpty()) {
            params.encodings.get(0).maxBitrateBps = 2500000;
        }
        sender.setParameters(params);

        pc.createOffer(new SdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sd) {
                pc.setLocalDescription(new SdpObserver() {
                    @Override public void onCreateSuccess(SessionDescription x) {}
                    @Override
                    public void onSetSuccess() {
                        JSObject d = new JSObject();
                        d.put("sdp", pc.getLocalDescription().description);
                        ScreenSharePlugin.emit("rtcOffer", d);
                    }
                    @Override public void onCreateFailure(String e) {}
                    @Override public void onSetFailure(String e) {}
                }, sd);
            }
            @Override public void onSetSuccess() {}
            @Override public void onCreateFailure(String e) {}
            @Override public void onSetFailure(String e) {}
        }, new MediaConstraints());
    }

    static void setAnswer(String sdp) {
        if (pc == null || sdp == null) return;
        pc.setRemoteDescription(new SdpObserver() {
            @Override public void onCreateSuccess(SessionDescription s) {}
            @Override public void onSetSuccess() {}
            @Override public void onCreateFailure(String e) {}
            @Override public void onSetFailure(String e) {}
        }, new SessionDescription(SessionDescription.Type.ANSWER, sdp));
    }

    static void addRemoteIce(String cand, String mid, int idx) {
        if (pc == null || cand == null) return;
        pc.addIceCandidate(new IceCandidate(mid, idx, cand));
    }

    static void stop() {
        try {
            if (capturer != null) capturer.stopCapture();
        } catch (Exception e) {
            // ya estaba detenida
        }
        if (capturer != null) capturer.dispose();
        if (track != null) track.dispose();
        if (source != null) source.dispose();
        if (helper != null) helper.dispose();
        if (pc != null) pc.close();
        capturer = null;
        track = null;
        source = null;
        helper = null;
        pc = null;
    }

    private static class Observer implements PeerConnection.Observer {
        @Override public void onSignalingChange(PeerConnection.SignalingState s) {}
        @Override public void onIceConnectionChange(PeerConnection.IceConnectionState s) {}
        @Override public void onIceConnectionReceivingChange(boolean b) {}
        @Override public void onIceGatheringChange(PeerConnection.IceGatheringState s) {}
        @Override
        public void onIceCandidate(IceCandidate c) {
            JSObject d = new JSObject();
            d.put("candidate", c.sdp);
            d.put("mid", c.sdpMid);
            d.put("idx", c.sdpMLineIndex);
            ScreenSharePlugin.emit("rtcIce", d);
        }
        @Override public void onIceCandidatesRemoved(IceCandidate[] c) {}
        @Override public void onAddStream(MediaStream s) {}
        @Override public void onRemoveStream(MediaStream s) {}
        @Override public void onDataChannel(DataChannel d) {}
        @Override public void onRenegotiationNeeded() {}
        @Override public void onAddTrack(RtpReceiver r, MediaStream[] s) {}
    }
}
