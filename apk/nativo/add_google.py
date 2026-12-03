import re

p = 'android/build.gradle'
t = open(p, encoding='utf-8').read()
if 'google-services' not in t:
    t = t.replace('dependencies {', "dependencies {\n        classpath 'com.google.gms:google-services:4.4.2'", 1)
    open(p, 'w', encoding='utf-8').write(t)

p = 'android/app/build.gradle'
t = open(p, encoding='utf-8').read()
if 'com.google.gms.google-services' not in t:
    t = t + "\napply plugin: 'com.google.gms.google-services'\n"
    open(p, 'w', encoding='utf-8').write(t)

print('Google nativo configurado')
