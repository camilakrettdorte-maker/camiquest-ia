#!/usr/bin/env python3
from pathlib import Path
import re,json
from xml.sax.saxutils import escape
root=Path(__file__).resolve().parent
src=root/'app/src/main'
def put(path,txt):
 p=root/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(txt,encoding='utf-8')
site=(root.parent/'index.html').read_text(encoding='utf-8')
blocks=json.loads(re.search(r'const MED_BLOCKS=(\[.*?\]);',site).group(1))
url=re.search(r"const URL_SB='([^']+)'",site).group(1)
key=re.search(r"const KEY='([^']+)'",site).group(1)
assert key.startswith('sb_publishable_') and len(blocks)==135
put('app/src/main/assets/config.json',json.dumps({'url':url,'key':key,'blocks':blocks},ensure_ascii=False))
put('settings.gradle',"""pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = 'CamiQuestWidgets'
include ':app'
""")
put('build.gradle',"plugins { id 'com.android.application' version '8.7.3' apply false }\n")
put('app/build.gradle',"""plugins { id 'com.android.application' }
android {
 namespace 'br.com.camiquest.widgets'
 compileSdk 35
 defaultConfig { applicationId 'br.com.camiquest.widgets'; minSdk 26; targetSdk 35; versionCode 1; versionName '1.0-preview' }
 compileOptions { sourceCompatibility JavaVersion.VERSION_17; targetCompatibility JavaVersion.VERSION_17 }
}
""")
ns='xmlns:android="http://schemas.android.com/apk/res/android"'
providers=[('Today','Hoje','today',250,210),('Week','Semana','week',250,270),('Reviews','Revisões','reviews',250,180)]
receivers=''.join(f'<receiver android:name=".MainActivity\${cls}" android:exported="false" android:label="CamiQuest · {label}"><intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter><meta-data android:name="android.appwidget.provider" android:resource="@xml/{name}"/></receiver>'.replace('\\$','$') for cls,label,name,w,h in providers)
put('app/src/main/AndroidManifest.xml',f'''<manifest {ns}><uses-permission android:name="android.permission.INTERNET"/><application android:label="CamiQuest Widgets" android:icon="@drawable/icon" android:theme="@android:style/Theme.Material.Light.NoActionBar" android:allowBackup="false" android:usesCleartextTraffic="false"><activity android:name=".MainActivity" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><activity android:name=".MainActivity$ActionActivity" android:exported="false"/><service android:name=".MainActivity$RefreshJob" android:permission="android.permission.BIND_JOB_SERVICE" android:exported="true"/>{receivers}</application></manifest>''')
for cls,label,name,w,h in providers:
 put(f'app/src/main/res/xml/{name}.xml',f'<appwidget-provider {ns} android:minWidth="{w}dp" android:minHeight="{h}dp" android:minResizeWidth="180dp" android:minResizeHeight="100dp" android:updatePeriodMillis="1800000" android:initialLayout="@layout/widget" android:resizeMode="horizontal|vertical" android:widgetCategory="home_screen" android:description="@string/{name}_description"/>')
put('app/src/main/res/values/strings.xml','<resources>'+''.join(f'<string name="{name}_description">CamiQuest · {label}</string>' for cls,label,name,w,h in providers)+'</resources>')
put('app/src/main/res/drawable/icon.xml',f'''<vector {ns} android:width="48dp" android:height="48dp" android:viewportWidth="48" android:viewportHeight="48"><path android:fillColor="#84E3CC" android:pathData="M0,0h48v48h-48z"/><path android:fillColor="#245C50" android:pathData="M4,24h10l4,-9 7,18 5,-9h14v3h-12l-8,15 -7,-18 -2,3h-11z"/></vector>''')
for folder,colors in [('values',('#E4F7F0','#245C50','#52665E','#F1EAF8','#F6FAF8')),('values-night',('#202F2A','#DDF5ED','#B6CEC5','#352B40','#26352F'))]:
 put(f'app/src/main/res/{folder}/colors.xml','<resources>'+''.join(f'<color name="{n}">{v}</color>' for n,v in zip(['today_bg','ink','muted','review_bg','week_bg'],colors))+'</resources>')
for name in ['today','week','review']:
 put(f'app/src/main/res/drawable/{name}_bg.xml',f'<shape {ns}><solid android:color="@color/{name}_bg"/><corners android:radius="20dp"/></shape>')
put('app/src/main/res/layout/widget.xml',f'''<LinearLayout {ns} android:id="@+id/root" android:orientation="vertical" android:layout_width="match_parent" android:layout_height="match_parent" android:padding="12dp" android:background="@drawable/today_bg"><LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center_vertical"><TextView android:id="@+id/title" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:text="CAMIQUEST" android:textColor="@color/ink" android:textStyle="bold" android:textSize="14sp"/><TextView android:id="@+id/refresh" android:layout_width="40dp" android:layout_height="36dp" android:gravity="center" android:text="↻" android:textSize="22sp" android:textColor="@color/ink" android:contentDescription="Atualizar"/></LinearLayout><TextView android:id="@+id/status" android:layout_width="match_parent" android:layout_height="wrap_content" android:textSize="11sp" android:textColor="@color/muted"/><LinearLayout android:id="@+id/rows" android:orientation="vertical" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1"/><TextView android:id="@+id/footer" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingTop="5dp" android:text="Abrir CamiQuest ›" android:textSize="12sp" android:textColor="@color/ink"/></LinearLayout>''')
put('app/src/main/res/layout/row.xml',f'''<TextView {ns} android:id="@+id/row_text" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingTop="4dp" android:paddingBottom="4dp" android:textColor="@color/ink" android:textSize="13sp" android:maxLines="2" android:ellipsize="end"/>''')
