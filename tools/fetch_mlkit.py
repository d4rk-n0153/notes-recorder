#!/usr/bin/env python3
# Download ML Kit Translate + transitive deps (AAR/JAR) without Gradle.
# Extracts classes.jar files, res/ dirs, and merges library manifests into
# build/AndroidManifest.xml (from app AndroidManifest.xml).
import os, re, sys, zipfile, urllib.request, xml.etree.ElementTree as ET
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT=os.path.join(ROOT,"build-deps","mlkit")
REPOS=["https://dl.google.com/dl/android/maven2","https://repo1.maven.org/maven2"]
NS="{http://schemas.android.com/apk/res/android}"
ET.register_namespace("android","http://schemas.android.com/apk/res/android")
def fetch(path):
    for r in REPOS:
        try:
            with urllib.request.urlopen(r+"/"+path,timeout=60) as f: return f.read()
        except Exception: pass
    raise Exception("not found "+path)
def vkey(v): return [int(x) if x.isdigit() else x for x in re.split(r'[.\-]',v)]
resolved={}
def resolve(g,a,v):
    key=(g,a)
    if key in resolved and vkey(resolved[key])>=vkey(v): return
    resolved[key]=v
    pom=fetch(f"{g.replace('.','/')}/{a}/{v}/{a}-{v}.pom")
    root=ET.fromstring(pom); ns={'m':'http://maven.apache.org/POM/4.0.0'}
    props={}
    pe=root.find('m:properties',ns)
    if pe is not None:
        for c in pe: props[c.tag.split('}')[1]]=c.text or ''
    for d in root.findall('.//m:dependencies/m:dependency',ns):
        def t(name):
            e=d.find('m:'+name,ns); s=e.text.strip() if e is not None and e.text else ''
            for k,val in props.items(): s=s.replace('${'+k+'}',val)
            return s
        if t('scope') in ('test','provided'): continue
        if t('optional')=='true': continue
        dv=t('version')
        if not dv or dv.startswith('${') or dv.startswith('['): continue
        if not excluded(t('artifactId')): resolve(t('groupId'),t('artifactId'),dv)
EXCLUDE={"appcompat","appcompat-resources","fragment","emoji2","emoji2-views-helper","rxjava","reactor-core","jna","jna-platform","guava","failureaccess","slf4j-api","reactive-streams"}
def excluded(a): return a in EXCLUDE or a.startswith("kotlinx-coroutines-") and a not in ("kotlinx-coroutines-android","kotlinx-coroutines-core","kotlinx-coroutines-core-jvm")
resolve("com.google.mlkit","translate","17.0.3")
print("deps:",len(resolved))
os.makedirs(os.path.join(OUT,"jars"),exist_ok=True)
os.makedirs(os.path.join(OUT,"res"),exist_ok=True)
manifests=[]; packages=[]
for (g,a),v in sorted(resolved.items()):
    base=f"{g.replace('.','/')}/{a}/{v}/{a}-{v}"
    data=None; ext=None
    for e in ("aar","jar"):
        cached=os.path.join(OUT,f"{a}-{v}.{e}")
        if os.path.exists(cached): data=open(cached,"rb").read(); ext=e; break
        try: data=fetch(base+"."+e); ext=e; break
        except Exception: pass
    if data is None: print("SKIP",g,a,v); continue
    dest=os.path.join(OUT,f"{a}-{v}.{ext}")
    open(dest,"wb").write(data)
    if ext=="jar":
        open(os.path.join(OUT,"jars",f"{a}-{v}.jar"),"wb").write(data)
    else:
        z=zipfile.ZipFile(dest)
        names=z.namelist()
        if "classes.jar" in names:
            open(os.path.join(OUT,"jars",f"{a}-{v}.jar"),"wb").write(z.read("classes.jar"))
        for n in names:
            if n.startswith("libs/") and n.endswith(".jar"):
                open(os.path.join(OUT,"jars",os.path.basename(n)),"wb").write(z.read(n))
            if n.startswith("res/") and not n.endswith("/"):
                p=os.path.join(OUT,"res",a,n[4:]); os.makedirs(os.path.dirname(p),exist_ok=True)
                open(p,"wb").write(z.read(n))
        if "AndroidManifest.xml" in names:
            manifests.append(z.read("AndroidManifest.xml"))
    print(g,a,v,ext)
# merge manifests
app=ET.parse(os.path.join(ROOT,"AndroidManifest.xml")); aroot=app.getroot()
app_el=aroot.find("application")
seen=set()
for m in manifests:
    try: r=ET.fromstring(m)
    except Exception: continue
    pkg=r.get("package")
    if pkg: packages.append(pkg)
    for child in r:
        if child.tag=="application":
            for c in child:
                key=ET.tostring(c)
                if key not in seen: seen.add(key); app_el.append(c)
        elif child.tag in ("uses-permission","uses-feature","permission","queries"):
            key=ET.tostring(child)
            if key not in seen: seen.add(key); aroot.append(child)
os.makedirs(os.path.join(ROOT,"build"),exist_ok=True)
app.write(os.path.join(ROOT,"build","AndroidManifest.xml"),xml_declaration=True,encoding="utf-8")
open(os.path.join(OUT,"packages.txt"),"w").write(":".join(sorted(set(packages))))
print("packages:",sorted(set(packages)))
