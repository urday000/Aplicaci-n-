import os
import shutil

base = 'android/app/src/main'
pkg = os.path.join(base, 'java/com/luma/app')
os.makedirs(pkg, exist_ok=True)

shutil.copy('nativo/java/ScreenSharePlugin.java', pkg)
shutil.copy('nativo/java/ScreenShareService.java', pkg)

main = os.path.join(pkg, 'MainActivity.java')
open(main, 'w', encoding='utf-8').write('''package com.luma.app;

import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(ScreenSharePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
''')

manifest = os.path.join(base, 'AndroidManifest.xml')
txt = open(manifest, encoding='utf-8').read()
if 'ScreenShareService' not in txt:
    perms = (
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />\n'
        '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />\n'
    )
    service = (
        '    <service android:name=".ScreenShareService" android:exported="false"'
        ' android:foregroundServiceType="mediaProjection" />\n'
    )
    txt = txt.replace('<application', perms + '    <application', 1)
    txt = txt.replace('</application>', service + '    </application>', 1)
    open(manifest, 'w', encoding='utf-8').write(txt)

import glob
for dst in glob.glob(os.path.join(base, 'res', 'drawable*', 'splash.png')):
    shutil.copy('nativo/splash.png', dst)
print('Compartir pantalla (captura) y pantalla de inicio añadidas')
