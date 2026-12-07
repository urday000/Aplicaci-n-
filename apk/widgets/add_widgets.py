import glob
import os
import shutil

SRC = 'widgets'
base = 'android/app/src/main'

pkg_dir = os.path.join(base, 'java/com/luma/app/widget')
os.makedirs(pkg_dir, exist_ok=True)

items = []
for root, dirs, files in os.walk(SRC):
    for f in files:
        items.append((os.path.join(root, f), os.path.basename(root), f))

# Copia primero las rutas largas y al final las cortas, así las rutas correctas ganan
items.sort(key=lambda t: len(t[0]), reverse=True)

copiados = 0
for path, parent, f in items:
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

receivers = []
if 'CounterWidget' not in txt:
    receivers.append('''
    <receiver android:name=".widget.CounterWidget" android:exported="false">
        <intent-filter>
            <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
        </intent-filter>
        <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_counter_info" />
    </receiver>''')
if 'DistanceWidget' not in txt:
    receivers.append('''
    <receiver android:name=".widget.DistanceWidget" android:exported="false">
        <intent-filter>
            <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
        </intent-filter>
        <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_distance_info" />
    </receiver>''')
if 'DrawWidget' not in txt:
    receivers.append('''
    <receiver android:name=".widget.DrawWidget" android:exported="false">
        <intent-filter>
            <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
        </intent-filter>
        <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_draw_info" />
    </receiver>''')
if receivers:
    assert txt.count('</application>') == 1
    txt = txt.replace('</application>', '\n'.join(receivers) + '\n    </application>')
    open(manifest, 'w', encoding='utf-8').write(txt)

print('Archivos copiados:', copiados)
print('Widgets añadidos')
