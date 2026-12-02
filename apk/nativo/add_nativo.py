import os
import shutil

base = 'android/app/src/main'
pkg = os.path.join(base, 'java/com/luma/app')
os.makedirs(pkg, exist_ok=True)

shutil.copy('nativo/java/ScreenSharePlugin.java', pkg)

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

print('Compartir pantalla añadido')
