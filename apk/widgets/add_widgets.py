import os
import shutil

SRC = 'widgets'
base = 'android/app/src/main'

pkg_dir = os.path.join(base, 'java/com/luma/app/widget')
os.makedirs(pkg_dir, exist_ok=True)

copiados = 0
for root, dirs, files in os.walk(SRC):
    parent = os.path.basename(root)
    for f in files:
        path = os.path.join(root, f)
        if f.endswith('.java'):
            shutil.copy(path, pkg_dir)
            copiados += 1
        elif f.endswith('.xml') and parent in ('drawable', 'layout', 'xml'):
            dest = os.path.join(base, 'res', parent)
            os.makedirs(dest, exist_ok=True)
            shutil.copy(path, dest)
            copiados += 1

manifest = os.path.join(base, 'AndroidManifest.xml')
txt = open(manifest, encoding='utf-8').read()
if 'CounterWidget' not in txt:
    receivers = '''
    <receiver android:name=".widget.CounterWidget" android:exported="false">
        <intent-filter>
            <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
        </intent-filter>
        <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_counter_info" />
    </receiver>
    <receiver android:name=".widget.DistanceWidget" android:exported="false">
        <intent-filter>
            <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
        </intent-filter>
        <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_distance_info" />
    </receiver>
'''
    assert txt.count('</application>') == 1
    txt = txt.replace('</application>', receivers + '    </application>')
    open(manifest, 'w', encoding='utf-8').write(txt)

print('Archivos copiados:', copiados)
print('Widgets añadidos')
