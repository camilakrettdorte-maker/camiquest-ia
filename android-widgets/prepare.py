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
 defaultConfig { applicationId 'br.com.camiquest.widgets'; minSdk 26; targetSdk 35; versionCode 4; versionName '1.3-cards' }
 compileOptions { sourceCompatibility JavaVersion.VERSION_17; targetCompatibility JavaVersion.VERSION_17 }
}
""")
ns='xmlns:android="http://schemas.android.com/apk/res/android"'
providers=[('Today','Hoje','today',250,110),('Week','Semana','week',250,250),('Reviews','Revisões','reviews',250,180)]
receivers=''.join(f'<receiver android:name=".MainActivity\${cls}" android:exported="false" android:label="CamiQuest · {label}"><intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter><meta-data android:name="android.appwidget.provider" android:resource="@xml/{name}"/></receiver>'.replace('\\$','$') for cls,label,name,w,h in providers)
put('app/src/main/AndroidManifest.xml',f'''<manifest {ns}><uses-permission android:name="android.permission.INTERNET"/><application android:label="CamiQuest Widgets" android:icon="@drawable/icon" android:theme="@android:style/Theme.Material.Light.NoActionBar" android:allowBackup="false" android:usesCleartextTraffic="false"><activity android:name=".MainActivity" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><activity android:name=".MainActivity$ActionActivity" android:exported="false"/><service android:name=".MainActivity$RefreshJob" android:permission="android.permission.BIND_JOB_SERVICE" android:exported="true"/>{receivers}</application></manifest>''')
for cls,label,name,w,h in providers:
 put(f'app/src/main/res/xml/{name}.xml',f'<appwidget-provider {ns} android:minWidth="{w}dp" android:minHeight="{h}dp" android:targetCellWidth="4" android:targetCellHeight="{2 if name=='today' else 4 if name=='week' else 3}" android:minResizeWidth="180dp" android:minResizeHeight="100dp" android:updatePeriodMillis="1800000" android:initialLayout="@layout/widget" android:resizeMode="horizontal|vertical" android:widgetCategory="home_screen" android:description="@string/{name}_description"/>')
put('app/src/main/res/values/strings.xml','<resources>'+''.join(f'<string name="{name}_description">CamiQuest · {label}</string>' for cls,label,name,w,h in providers)+'</resources>')
put('app/src/main/res/drawable/icon.xml',f'''<vector {ns} android:width="48dp" android:height="48dp" android:viewportWidth="48" android:viewportHeight="48"><path android:fillColor="#84E3CC" android:pathData="M0,0h48v48h-48z"/><path android:fillColor="#245C50" android:pathData="M4,24h10l4,-9 7,18 5,-9h14v3h-12l-8,15 -7,-18 -2,3h-11z"/></vector>''')
# Pastel palette stays light independently of device night mode.
colors={'today_bg':'#DDF3EA','week_bg':'#EEE7F7','review_bg':'#F8E7E3','ink':'#2F5D50','muted':'#5E7A70','week_ink':'#5B4E72','week_muted':'#7C6F92','review_ink':'#6B4C4A','review_muted':'#8A6A68','mint':'#A9D8C0','lavender':'#CDBEE6','late':'#F4B3A8','due':'#F6E3A1','future':'#CFE8D5','neutral':'#D9D9D9','soft_white':'#F9F6F3','week_soft':'#F7F2FC','mint_soft':'#F2FAF6','area_cm':'#C5E9DD','area_cg':'#F8CFC6','area_go':'#DED0EB','area_ped':'#F9E6B0','area_prev':'#D5E9BD','area_rad':'#D5E4F4','area_rest':'#EAE3EE','area_sim':'#DCE4F5'}
put('app/src/main/res/values/colors.xml','<resources>'+''.join(f'<color name="{n}">{v}</color>' for n,v in colors.items())+'</resources>')
for name,color in [('today_bg','today_bg'),('week_bg','week_bg'),('review_bg','review_bg'),('late_chip','late'),('due_chip','due'),('future_chip','future'),('neutral_chip','neutral'),('mint_chip','mint'),('mint_soft_chip','mint_soft'),('week_chip','lavender'),('week_soft_chip','week_soft'),('cm_chip','area_cm'),('cg_chip','area_cg'),('go_chip','area_go'),('ped_chip','area_ped'),('prev_chip','area_prev'),('rad_chip','area_rad'),('rest_chip','area_rest'),('sim_chip','area_sim')]:
 radius=24 if name.endswith('_bg') else 12
 put(f'app/src/main/res/drawable/{name}.xml',f'<shape {ns}><solid android:color="@color/{color}"/><corners android:radius="{radius}dp"/></shape>')
put('app/src/main/res/layout/widget.xml',f'''<LinearLayout {ns}
 android:id="@+id/root" android:orientation="vertical" android:layout_width="match_parent" android:layout_height="match_parent" android:paddingLeft="12dp" android:paddingRight="12dp" android:paddingTop="9dp" android:paddingBottom="7dp" android:background="@drawable/today_bg">
 <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center_vertical">
 <TextView android:id="@+id/title" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:text="CamiQuest · Hoje" android:textColor="@color/ink" android:fontFamily="sans-serif-medium" android:includeFontPadding="false" android:textSize="19sp" android:maxLines="1"/>
 <TextView android:id="@+id/refresh" android:layout_width="32dp" android:layout_height="24dp" android:gravity="center" android:text="↻" android:fontFamily="sans-serif" android:includeFontPadding="false" android:textSize="20sp" android:textColor="@color/ink" android:contentDescription="Atualizar"/>
 </LinearLayout>
 <TextView android:id="@+id/status" android:layout_width="match_parent" android:layout_height="wrap_content" android:fontFamily="sans-serif" android:includeFontPadding="false" android:textSize="11sp" android:textColor="@color/muted" android:maxLines="1" android:ellipsize="end"/>
 <LinearLayout android:id="@+id/rows" android:orientation="vertical" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:paddingTop="3dp"/>
 <TextView android:id="@+id/footer" android:layout_width="match_parent" android:layout_height="wrap_content" android:fontFamily="sans-serif-medium" android:includeFontPadding="false" android:text="Abrir CamiQuest ›" android:textSize="11sp" android:textColor="@color/ink" android:maxLines="1" android:ellipsize="end"/>
 </LinearLayout>''')
put('app/src/main/res/layout/row.xml',f'''<TextView {ns} android:id="@+id/row_text" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingTop="2dp" android:paddingBottom="2dp" android:textColor="@color/ink" android:fontFamily="sans-serif" android:includeFontPadding="false" android:textSize="12sp" android:maxLines="2" android:ellipsize="end"/>''')
put('app/src/main/res/layout/chip.xml',f'''<LinearLayout {ns} android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical" android:paddingBottom="2dp"><TextView android:id="@+id/row_text" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingLeft="7dp" android:paddingRight="5dp" android:paddingTop="2dp" android:paddingBottom="2dp" android:textColor="@color/ink" android:fontFamily="sans-serif-medium" android:includeFontPadding="false" android:textSize="11sp" android:maxLines="1" android:ellipsize="end"/></LinearLayout>''')
put('app/src/main/res/layout/pair.xml',f'''<LinearLayout {ns} android:orientation="horizontal" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingBottom="2dp"><LinearLayout android:id="@+id/left" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:orientation="vertical" android:paddingRight="2dp"/><LinearLayout android:id="@+id/right" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:orientation="vertical" android:paddingLeft="2dp"/></LinearLayout>''')
put('app/src/main/res/layout/triple.xml',f'''<LinearLayout {ns} android:orientation="horizontal" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingTop="2dp"><LinearLayout android:id="@+id/first" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:orientation="vertical" android:paddingRight="2dp"/><LinearLayout android:id="@+id/second" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:orientation="vertical" android:paddingLeft="1dp" android:paddingRight="1dp"/><LinearLayout android:id="@+id/third" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:orientation="vertical" android:paddingLeft="2dp"/></LinearLayout>''')

# Separate styles for larger, more readable rows and touch targets.
for name,pad,size,gravity,weight in [('theme',5,17,'center_vertical','sans-serif-medium'),('step',9,14,'center','sans-serif-medium'),('spaced',5,13,'center_vertical','sans-serif')]:
 put(f'app/src/main/res/layout/{name}.xml',f'''<LinearLayout {ns} android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical" android:paddingBottom="4dp"><TextView android:id="@+id/row_text" android:layout_width="match_parent" android:layout_height="wrap_content" android:paddingLeft="9dp" android:paddingRight="9dp" android:paddingTop="{pad}dp" android:paddingBottom="{pad}dp" android:textColor="@color/ink" android:fontFamily="{weight}" android:gravity="{gravity}" android:includeFontPadding="false" android:textSize="{size}sp" android:maxLines="2" android:ellipsize="end"/></LinearLayout>''')

# Two distinct typographic levels, matching the approved preview.
put('app/src/main/res/layout/detail_card.xml',f'''<LinearLayout {ns} android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical" android:paddingBottom="4dp">
 <LinearLayout android:id="@+id/card_surface" android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical" android:paddingLeft="9dp" android:paddingRight="9dp" android:paddingTop="4dp" android:paddingBottom="4dp">
 <TextView android:id="@+id/card_meta" android:layout_width="match_parent" android:layout_height="wrap_content" android:fontFamily="sans-serif-medium" android:includeFontPadding="false" android:textSize="10sp" android:maxLines="1" android:ellipsize="end"/>
 <TextView android:id="@+id/card_topic" android:layout_width="match_parent" android:layout_height="wrap_content" android:fontFamily="sans-serif" android:includeFontPadding="false" android:paddingTop="2dp" android:textSize="13sp" android:maxLines="2" android:ellipsize="end"/>
 </LinearLayout>
 </LinearLayout>''')
put('app/src/main/res/layout/today_topic.xml',f'''<TextView {ns} android:id="@+id/row_text" android:layout_width="match_parent" android:layout_height="wrap_content" android:fontFamily="sans-serif-medium" android:includeFontPadding="false" android:textSize="18sp" android:maxLines="2" android:ellipsize="end" android:paddingTop="4dp" android:paddingBottom="6dp"/>''')
