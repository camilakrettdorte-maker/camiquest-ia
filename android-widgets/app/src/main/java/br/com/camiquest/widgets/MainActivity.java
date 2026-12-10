package br.com.camiquest.widgets;

import android.app.*;
import android.app.job.*;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.security.keystore.*;
import android.text.InputType;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.SecretKey;

public class MainActivity extends Activity {
 static final String SITE="https://camilakrettdorte-maker.github.io/camiquest-ia/";
 static final String STORE="cq_widget_secure", ALIAS="cq_widgets_aes";
 static final ExecutorService IO=Executors.newSingleThreadExecutor();
 static final String[] PHASES={"pre","theory","post"};
 static final String[] PHASE_LABELS={"Questões pré · Resiprova","Aula · Medway","Questões pós · Resiprova"};
 static final Class<?>[] WIDGETS={Today.class,Week.class,Reviews.class};
 static final String[] NAMES={"Hoje","Semana","Revisões"};
 static JSONObject config;
 LinearLayout body; TextView status; EditText email,password;
 static JSONObject obj(JSONObject x,String k){JSONObject y=x.optJSONObject(k);return y==null?new JSONObject():y;}
 static JSONArray arr(JSONObject x,String k){JSONArray y=x.optJSONArray(k);return y==null?new JSONArray():y;}
 static JSONObject ensure(JSONObject x,String k)throws JSONException{JSONObject y=x.optJSONObject(k);if(y==null){y=new JSONObject();x.put(k,y);}return y;}
 static String read(InputStream in)throws IOException{try(InputStream src=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];for(int n;(n=src.read(b))!=-1;)out.write(b,0,n);return out.toString("UTF-8");}}
 static synchronized JSONObject cfg(Context c)throws Exception{if(config==null)config=new JSONObject(read(c.getAssets().open("config.json")));return config;}
 static SecretKey key()throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(ALIAS)){KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();}return (SecretKey)ks.getKey(ALIAS,null);}
 static void store(Context c,String k,JSONObject value)throws Exception{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());byte[] crypt=cipher.doFinal(value.toString().getBytes(StandardCharsets.UTF_8));String v=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(crypt,Base64.NO_WRAP);if(!c.getSharedPreferences(STORE,0).edit().putString(k,v).commit())throw new IOException("Falha ao salvar.");}
 static JSONObject get(Context c,String k){try{String s=c.getSharedPreferences(STORE,0).getString(k,"");if(s.isEmpty())return new JSONObject();String[] p=s.split(":");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));return new JSONObject(new String(cipher.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),StandardCharsets.UTF_8));}catch(Exception e){return new JSONObject();}}
 static boolean logged(Context c){return !get(c,"auth").optString("refresh_token").isEmpty();}
 static class HttpError extends IOException{final int code;HttpError(int c){super("Servidor respondeu "+c);code=c;}}
 static String request(Context c,String path,String method,JSONObject data,String token)throws Exception{JSONObject conf=cfg(c);HttpURLConnection h=(HttpURLConnection)new URL(conf.getString("url")+path).openConnection();try{h.setConnectTimeout(12000);h.setReadTimeout(20000);h.setRequestMethod(method);h.setRequestProperty("apikey",conf.getString("key"));h.setRequestProperty("Accept","application/json");if(token!=null&&!token.isEmpty())h.setRequestProperty("Authorization","Bearer "+token);if(method.equals("PATCH"))h.setRequestProperty("Prefer","return=representation");if(data!=null){h.setDoOutput(true);h.setRequestProperty("Content-Type","application/json");try(OutputStream out=h.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}}int code=h.getResponseCode();if(code<200||code>=300)throw new HttpError(code);return read(h.getInputStream());}finally{h.disconnect();}}
 static JSONObject auth(Context c,JSONObject result)throws Exception{JSONObject a=new JSONObject();a.put("access_token",result.getString("access_token"));a.put("refresh_token",result.getString("refresh_token"));a.put("uid",result.getJSONObject("user").getString("id"));a.put("expires",System.currentTimeMillis()+result.optLong("expires_in",3600)*1000);store(c,"auth",a);return a;}
 static JSONObject token(Context c)throws Exception{JSONObject a=get(c,"auth");if(a.optString("refresh_token").isEmpty())throw new IOException("Entre na sua conta CamiQuest.");if(a.optLong("expires")>System.currentTimeMillis()+60000)return a;try{return auth(c,new JSONObject(request(c,"/auth/v1/token?grant_type=refresh_token","POST",new JSONObject().put("refresh_token",a.getString("refresh_token")),null)));}catch(HttpError e){if(e.code==400||e.code==401){c.getSharedPreferences(STORE,0).edit().clear().apply();throw new IOException("Sessão expirada. Entre novamente.");}throw e;}}
 static JSONObject row(Context c,JSONObject a)throws Exception{JSONArray x=new JSONArray(request(c,"/rest/v1/study_state?select=payload,revision&user_id=eq."+Uri.encode(a.getString("uid")),"GET",null,a.getString("access_token")));if(x.length()!=1)throw new IOException("Abra a CamiQuest web e sincronize sua agenda primeiro.");return x.getJSONObject(0);}
 static JSONObject med(JSONObject row)throws Exception{return row.getJSONObject("payload").getJSONObject("state").getJSONObject("medway");}
 static void cache(Context c,JSONObject row)throws Exception{store(c,"agenda",new JSONObject().put("medway",med(row)).put("synced",System.currentTimeMillis()));}
 static void refresh(Context c)throws Exception{if(logged(c))cache(c,row(c,token(c)));renderAll(c);}
 static LocalDate today(){return LocalDate.now();}
 static String shortDate(LocalDate d){return d.format(DateTimeFormatter.ofPattern("dd/MM"));}
 static LocalDate reviewDate(LocalDate d,int n){LocalDate x=d.plusDays(n);while(x.getDayOfWeek()==DayOfWeek.SUNDAY||x.toString().equals("2026-12-25")||x.toString().equals("2027-01-01"))x=x.plusDays(1);return x;}
 static List<JSONObject> blocks(Context c)throws Exception{JSONArray a=cfg(c).getJSONArray("blocks");List<JSONObject> out=new ArrayList<>();for(int i=0;i<a.length();i++)out.add(a.getJSONObject(i));return out;}
 static String date(JSONObject m,JSONObject b){return obj(m,"dates").optString(b.optString("id"),b.optString("date"));}
 static JSONObject blockFor(Context c,JSONObject m,LocalDate d)throws Exception{for(JSONObject b:blocks(c))if(date(m,b).equals(d.toString()))return b;return null;}
 static String title(JSONObject b){if(b==null)return "";JSONArray a=arr(b,"lessons");StringJoiner j=new StringJoiner(" + ");for(int i=0;i<a.length();i++)j.add(a.optJSONObject(i).optString("title"));return j.toString();}
 static boolean checked(JSONObject m,String id,String phase){return obj(m,"done").has(id)||obj(obj(m,"steps"),id).optBoolean(phase,false);}
 static boolean has(JSONArray a,String s){for(int i=0;i<a.length();i++)if(s.equals(a.optString(i)))return true;return false;}
 static class Review{String id,title;LocalDate date;int n;boolean done;Review(String i,String t,LocalDate d,int n,boolean v){id=i;title=t;date=d;this.n=n;done=v;}}
 static List<Review> reviews(Context c,JSONObject m)throws Exception{List<Review> list=new ArrayList<>();for(JSONObject b:blocks(c)){JSONArray a=arr(b,"lessons");for(int i=0;i<a.length();i++){JSONObject l=a.getJSONObject(i);String id=l.getString("id"),d=obj(m,"done").optString(id);if(d.isEmpty())continue;LocalDate done;try{done=LocalDate.parse(d);}catch(Exception e){continue;}if(done.isAfter(today()))continue;for(int n:new int[]{1,7,30}){String rid=(a.length()==1?b.getString("id"):id)+"-"+n;list.add(new Review(rid,l.getString("title"),reviewDate(done,n),n,has(arr(m,"reviews"),rid)));}}}list.sort(Comparator.comparing(r->r.date));return list;}
 static void change(Context c,String kind,String id,String phase,boolean desired,String expected)throws Exception{JSONObject a=token(c);for(int tries=0;tries<2;tries++){JSONObject r=row(c,a),m=med(r);if(kind.equals("step")){if(!Arrays.asList(PHASES).contains(phase))throw new IOException("Etapa inválida.");boolean found=false;for(JSONObject b:blocks(c)){JSONArray ls=arr(b,"lessons");for(int i=0;i<ls.length();i++)if(id.equals(ls.getJSONObject(i).optString("id"))&&date(m,b).equals(expected))found=true;}if(!found)throw new IOException("A agenda mudou. Atualize o widget.");JSONObject steps=ensure(m,"steps"),done=ensure(m,"done"),v=ensure(steps,id);boolean all=true;for(String p:PHASES){boolean value=p.equals(phase)?desired:checked(m,id,p);v.put(p,value);all&=value;}if(all){if(!done.has(id))done.put(id,today().toString());}else done.remove(id);
 }else if(kind.equals("review")){boolean found=false;for(Review rv:reviews(c,m))if(rv.id.equals(id)&&rv.date.toString().equals(expected))found=true;if(!found)throw new IOException("A revisão mudou. Atualize o widget.");JSONArray next=new JSONArray(),old=arr(m,"reviews");for(int i=0;i<old.length();i++)if(!old.optString(i).equals(id))next.put(old.get(i));if(desired)next.put(id);m.put("reviews",next);}else throw new IOException("Ação inválida.");
 long rev=r.getLong("revision");JSONObject body=new JSONObject().put("payload",r.getJSONObject("payload")).put("revision",rev+1).put("updated_at",Instant.now().toString());
 JSONArray patched=new JSONArray(request(c,"/rest/v1/study_state?user_id=eq."+Uri.encode(a.getString("uid"))+"&revision=eq."+rev+"&select=payload,revision","PATCH",body,a.getString("access_token")));if(patched.length()==1){cache(c,patched.getJSONObject(0));renderAll(c);return;}}
 throw new IOException("Outra alteração ocorreu ao mesmo tempo. Atualize e tente novamente.");}
 static PendingIntent click(Context c,String kind,String id,String phase,boolean desired,String expected){Intent i=new Intent(c,ActionActivity.class);i.putExtra("kind",kind).putExtra("id",id).putExtra("phase",phase).putExtra("desired",desired).putExtra("expected",expected);i.setData(Uri.parse("camiquest-widget://"+kind+"/"+Uri.encode(id)+"/"+phase+"/"+desired+"/"+expected));return PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static PendingIntent openApp(Context c){return PendingIntent.getActivity(c,99,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static final int GREEN=0xff2f5d50,LAVENDER=0xff5b4e72,ROSE=0xff6b4c4a;
 static RemoteViews line(Context c,String text,PendingIntent action,int ink,int bg,int size,int lines,boolean compact){
 return styled(c,text,action,ink,bg,size,lines,compact?1:2,bg==0?R.layout.row:R.layout.chip);
 }
 static RemoteViews styled(Context c,String text,PendingIntent action,int ink,int bg,int size,int lines,int pad,int layout){
 RemoteViews row=new RemoteViews(c.getPackageName(),layout);
 row.setTextViewText(R.id.row_text,text);row.setTextColor(R.id.row_text,ink);
 row.setTextViewTextSize(R.id.row_text,android.util.TypedValue.COMPLEX_UNIT_SP,size);
 row.setInt(R.id.row_text,"setMaxLines",lines);
 if(bg!=0)row.setInt(R.id.row_text,"setBackgroundResource",bg);
 int den=Math.max(1,Math.round(c.getResources().getDisplayMetrics().density));
 row.setViewPadding(R.id.row_text,(bg==0?0:8)*den,pad*den,(bg==0?0:8)*den,pad*den);
 if(action!=null)row.setOnClickPendingIntent(R.id.row_text,action);
 return row;
 }
 static void add(Context c,RemoteViews v,String text,PendingIntent action){v.addView(R.id.rows,line(c,text,action,GREEN,0,12,2,false));}
 static String brief(String title){return title.replace("Síndrome Coronariana e Diagnósticos Diferenciais","Síndrome coronariana").replace("Crescimento e Desenvolvimento na Infância e Adolescência","Crescimento e desenvolvimento").replace("Aspectos Históricos do SUS + A Evolução do SUS","História do SUS").replace("Aspectos Históricos do SUS","História do SUS");}
 static PendingIntent web(Context c){return click(c,"web","","",false,"");}
 static int areaBg(JSONObject b,LocalDate d){
 if(b==null)return d.getDayOfWeek()==DayOfWeek.SATURDAY?R.drawable.sim_chip:R.drawable.rest_chip;
 switch(b.optString("k")){case "CM":return R.drawable.cm_chip;case "CG":return R.drawable.cg_chip;case "GO":return R.drawable.go_chip;case "PED":return R.drawable.ped_chip;case "PREV":return R.drawable.prev_chip;case "RAD":return R.drawable.rad_chip;default:return R.drawable.rest_chip;}
 }
 static int areaInk(JSONObject b){
 if(b==null)return LAVENDER;
 switch(b.optString("k")){case "CM":return GREEN;case "CG":return 0xff74483d;case "GO":return LAVENDER;case "PED":return 0xff70551f;case "PREV":return 0xff48612c;case "RAD":return 0xff415c7b;default:return LAVENDER;}
 }
 static int px(Context c,int dp){return Math.round(dp*c.getResources().getDisplayMetrics().density);}
 static RemoteViews detailCard(Context c,String meta,String topic,int bg,int metaInk,int topicInk,int pad,int metaSize,int topicSize,int lines,PendingIntent action){
 RemoteViews row=new RemoteViews(c.getPackageName(),R.layout.detail_card);
 row.setInt(R.id.card_surface,"setBackgroundResource",bg);
 row.setViewPadding(R.id.card_surface,px(c,9),px(c,pad),px(c,9),px(c,pad));
 row.setTextViewText(R.id.card_meta,meta);row.setTextColor(R.id.card_meta,metaInk);
 row.setTextViewTextSize(R.id.card_meta,android.util.TypedValue.COMPLEX_UNIT_SP,metaSize);
 row.setTextViewText(R.id.card_topic,topic);row.setTextColor(R.id.card_topic,topicInk);
 row.setTextViewTextSize(R.id.card_topic,android.util.TypedValue.COMPLEX_UNIT_SP,topicSize);
 row.setInt(R.id.card_topic,"setMaxLines",lines);
 if(action!=null)row.setOnClickPendingIntent(R.id.card_surface,action);
 return row;
 }
 static RemoteViews weekItem(Context c,JSONObject m,List<Review> rs,LocalDate t,LocalDate d,String day,boolean compact,int pad)throws Exception{
 JSONObject b=blockFor(c,m,d);
 long n=rs.stream().filter(r->!r.done&&r.date.equals(d)).count();
 String text=(d.equals(t)?"▸ Hoje · ":"")+day+" "+shortDate(d)+" · "+brief(b==null?freeTitle(d):title(b))+(n>0?" · "+n+"R":"");
 String meta=day+" · "+shortDate(d)+(d.equals(t)?" — Hoje":"")+(n>0?" · "+n+" revisão(ões)":"");
 String topic=brief(b==null?freeTitle(d):title(b));
 if(compact)return styled(c,text,web(c),areaInk(b),areaBg(b,d),10,1,pad,R.layout.chip);
 return detailCard(c,meta,topic,areaBg(b,d),LAVENDER,0xff383c39,pad,10,13,1,web(c));
 }
static String freeTitle(LocalDate d){String s=d.toString();if(Arrays.asList("2026-12-07","2026-12-25","2027-01-01").contains(s))return "Pausa planejada";if(d.getDayOfWeek()==DayOfWeek.SUNDAY)return "Descanso / reposição";if(d.getDayOfWeek()==DayOfWeek.SATURDAY)return "Simulado misto";return "Dia livre / reposição";}
 static void render(Context c,int type,int id){
 try{
 RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
 int ink=type==0?GREEN:type==1?LAVENDER:ROSE;
 int muted=type==0?0xff5e7a70:type==1?0xff7c6f92:0xff8a6a68;
 v.setTextViewText(R.id.title,"CamiQuest · "+NAMES[type]);
 v.setTextColor(R.id.title,ink);v.setTextColor(R.id.refresh,ink);v.setTextColor(R.id.status,muted);v.setTextColor(R.id.footer,ink);
 v.setInt(R.id.root,"setBackgroundResource",type==0?R.drawable.today_bg:type==1?R.drawable.week_bg:R.drawable.review_bg);
 v.setOnClickPendingIntent(R.id.footer,web(c));
 v.setOnClickPendingIntent(R.id.refresh,click(c,"refresh","","",false,""));
 v.removeAllViews(R.id.rows);
 int height=AppWidgetManager.getInstance(c).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,110);
 boolean compact=height<175;
 v.setViewVisibility(R.id.status,compact?View.GONE:View.VISIBLE);
 JSONObject cached=get(c,"agenda"),m=cached.optJSONObject("medway");
 if(!logged(c)||m==null){
 v.setViewVisibility(R.id.status,View.VISIBLE);v.setTextViewText(R.id.status,"Entre para sincronizar");
 v.addView(R.id.rows,line(c,"Toque aqui para entrar",openApp(c),ink,0,12,2,compact));
 }else{
 long synced=cached.optLong("synced");String stamp=Instant.ofEpochMilli(synced).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM HH:mm"));
 v.setTextViewText(R.id.status,"Atualizado "+stamp);
 LocalDate t=today();List<Review> rs=reviews(c,m);
 int bodyHeight=Math.max(38,height-(compact?54:76));
 if(type==0){
 JSONObject b=blockFor(c,m,t);
 long pending=rs.stream().filter(r->!r.done&&!r.date.isAfter(t)).count();
 if(b==null){v.addView(R.id.rows,line(c,freeTitle(t),null,GREEN,0,13,2,compact));}
 else{
 JSONArray lessons=arr(b,"lessons");
 List<JSONObject> ordered=new ArrayList<>();
 for(int j=0;j<lessons.length();j++)ordered.add(lessons.getJSONObject(j));
 // Compact layout prioritizes the first unfinished lesson, with access to the full day below.
 if(compact)ordered.sort(Comparator.comparing(l->obj(m,"done").has(l.optString("id"))));
 int visible=compact?1:Math.max(1,Math.min(ordered.size(),bodyHeight/88));
 for(int j=0;j<visible&&j<ordered.size();j++){
 JSONObject l=ordered.get(j);String lid=l.getString("id");
 v.addView(R.id.rows,styled(c,brief(l.getString("title")),web(c),GREEN,0,compact?14:19,2,compact?2:5,R.layout.today_topic));
 RemoteViews triple=new RemoteViews(c.getPackageName(),R.layout.triple);
 int[] slots={R.id.first,R.id.second,R.id.third};
 String[] labels={"Pré","Aula","Pós"};
 for(int k=0;k<3;k++){boolean yes=checked(m,lid,PHASES[k]);triple.addView(slots[k],styled(c,(yes?"✓ ":"□ ")+labels[k],click(c,"step",lid,PHASES[k],!yes,t.toString()),GREEN,yes?R.drawable.mint_chip:R.drawable.mint_soft_chip,compact?12:15,1,compact?3:10,R.layout.step));}
 v.addView(R.id.rows,triple);
 }
 if(ordered.size()>visible)v.setTextViewText(R.id.footer,"+"+(ordered.size()-visible)+" aula(s) · "+pending+" revisão(ões) ›");
 else v.setTextViewText(R.id.footer,pending+(pending==1?" revisão pendente":" revisões pendentes")+" · Abrir ›");
 }
 if(b==null)v.setTextViewText(R.id.footer,pending+(pending==1?" revisão pendente":" revisões pendentes")+" · Abrir ›");
 }else if(type==1){
 LocalDate monday=t.minusDays(t.getDayOfWeek().getValue()-1);
 String[] days={"Seg","Ter","Qua","Qui","Sex","Sáb","Dom"};
 v.setTextViewText(R.id.status,shortDate(monday)+" a "+shortDate(monday.plusDays(6))+" · "+stamp);
 if(compact){
 for(int j=0;j<7;j+=2){RemoteViews pair=new RemoteViews(c.getPackageName(),R.layout.pair);
 pair.addView(R.id.left,weekItem(c,m,rs,t,monday.plusDays(j),days[j],true,1));
 if(j+1<7)pair.addView(R.id.right,weekItem(c,m,rs,t,monday.plusDays(j+1),days[j+1],true,1));
 v.addView(R.id.rows,pair);}
 }else{
 int pad=Math.max(1,Math.min(8,(bodyHeight/7-33)/2));
 for(int j=0;j<7;j++)v.addView(R.id.rows,weekItem(c,m,rs,t,monday.plusDays(j),days[j],false,pad));
 }
 v.setTextViewText(R.id.footer,shortDate(monday)+" – "+shortDate(monday.plusDays(6))+" · Abrir semana ›");
 }else{
 List<Review> pending=new ArrayList<>();for(Review r:rs)if(!r.done)pending.add(r);
 int reviewPad=compact?1:Math.max(2,Math.min(7,(bodyHeight/Math.max(1,Math.min(6,pending.size()))-33)/2));
 int cardHeight=33+reviewPad*2;
 int max=Math.max(1,Math.min(12,bodyHeight/(compact?19:cardHeight)));
 for(int j=0;j<Math.min(max,pending.size());j++){
 Review r=pending.get(j);boolean late=r.date.isBefore(t),due=r.date.equals(t);
 int bg=late?R.drawable.late_chip:due?R.drawable.due_chip:R.drawable.future_chip;
 String label=(late?"Atrasada":due?"Hoje":"Próxima")+" · "+shortDate(r.date)+" · D+"+r.n+" "+brief(r.title);
 int statusInk=late?0xff794439:due?0xff6c541e:GREEN;
 PendingIntent check=click(c,"review",r.id,"",true,r.date.toString());
 if(compact)v.addView(R.id.rows,styled(c,"□ "+label,check,statusInk,bg,11,1,2,R.layout.chip));
 else v.addView(R.id.rows,detailCard(c,shortDate(r.date)+" · D+"+r.n+" · "+(late?"Atrasada":due?"Hoje":"Próxima"),"□ "+brief(r.title),bg,ROSE,ROSE,reviewPad,10,14,1,check));
 }
 if(pending.isEmpty())v.addView(R.id.rows,line(c,"✓ Nenhuma revisão pendente",null,ROSE,R.drawable.future_chip,12,2,compact));
 int remaining=Math.max(0,pending.size()-max);
 v.setTextViewText(R.id.footer,remaining>0?"+"+remaining+" revisão(ões) · Ver todas ›":"Ver todas as revisões ›");
 }
 }
 AppWidgetManager.getInstance(c).updateAppWidget(id,v);
 }catch(Exception e){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);v.setTextViewText(R.id.status,"Abra o app para atualizar.");v.setOnClickPendingIntent(R.id.footer,openApp(c));AppWidgetManager.getInstance(c).updateAppWidget(id,v);}
 }
 static void renderAll(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);for(int k=0;k<WIDGETS.length;k++)for(int id:m.getAppWidgetIds(new ComponentName(c,WIDGETS[k])))render(c,k,id);}
 static void schedule(Context c){JobScheduler j=(JobScheduler)c.getSystemService(JOB_SCHEDULER_SERVICE);j.schedule(new JobInfo.Builder(21,new ComponentName(c,RefreshJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(0).build());}
 public static class Provider extends AppWidgetProvider{int type(){return 0;}public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)render(c,type(),id);schedule(c);}public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle b){render(c,type(),id);}}
 public static class Today extends Provider{}
 public static class Week extends Provider{int type(){return 1;}}
 public static class Reviews extends Provider{int type(){return 2;}}
 public static class RefreshJob extends JobService{public boolean onStartJob(JobParameters p){IO.execute(()->{try{refresh(this);}catch(Exception ignored){renderAll(this);}finally{jobFinished(p,false);}});return true;}public boolean onStopJob(JobParameters p){return false;}}
 static void website(Context c){c.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(SITE)));}
 public static class ActionActivity extends Activity{protected void onCreate(Bundle b){super.onCreate(b);String kind=getIntent().getStringExtra("kind");if("web".equals(kind)){website(this);finish();return;}if(!logged(this)){startActivity(new Intent(this,MainActivity.class));finish();return;}TextView t=new TextView(this);t.setPadding(24,48,24,24);t.setText("Sincronizando CamiQuest…");setContentView(t);IO.execute(()->{try{if("refresh".equals(kind))refresh(this);else change(this,kind,getIntent().getStringExtra("id"),getIntent().getStringExtra("phase"),getIntent().getBooleanExtra("desired",false),getIntent().getStringExtra("expected"));runOnUiThread(()->{Toast.makeText(this,"CamiQuest sincronizada",Toast.LENGTH_SHORT).show();finish();});}catch(Exception e){runOnUiThread(()->{new AlertDialog.Builder(this).setMessage(e instanceof HttpError?"Não foi possível sincronizar. Tente novamente.":e.getMessage()).setPositiveButton("OK",(d,w)->finish()).setOnCancelListener(d->finish()).show();});}});}}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
 void label(String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setPadding(0,dp(8),0,dp(8));body.addView(t);}
 void button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());body.addView(b);}
 void report(String t){runOnUiThread(()->status.setText(t));}
 void ui(){ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(24),dp(48),dp(24),dp(24));scroll.addView(body);setContentView(scroll);label("CamiQuest Widgets",26);label("Hoje · Semana · Revisões",16);status=new TextView(this);body.addView(status);if(logged(this)){status.setText("Conta conectada. Atualize para buscar sua agenda.");button("Sincronizar agora",()->{report("Sincronizando…");IO.execute(()->{try{refresh(this);report("Agenda atualizada ✓");}catch(Exception e){report("Falha na sincronização. Verifique a conexão ou entre novamente.");}});});for(int k=0;k<WIDGETS.length;k++){final int n=k;button("Adicionar widget "+NAMES[n],()->{AppWidgetManager m=AppWidgetManager.getInstance(this);if(m.isRequestPinAppWidgetSupported())m.requestPinAppWidget(new ComponentName(this,WIDGETS[n]),null,null);else Toast.makeText(this,"Pressione a tela inicial e escolha Widgets.",Toast.LENGTH_LONG).show();});}button("Sair da conta",()->{IO.execute(()->{cClear();renderAll(this);runOnUiThread(this::ui);});});}else{label("Use a mesma conta da CamiQuest. A senha é enviada somente ao serviço de autenticação e não é armazenada.",14);email=new EditText(this);email.setHint("E-mail");email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);body.addView(email);password=new EditText(this);password.setHint("Senha");password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);body.addView(password);button("Entrar",()->{String e=email.getText().toString().trim(),p=password.getText().toString();if(e.isEmpty()||p.isEmpty()){report("Preencha e-mail e senha.");return;}password.setText("");report("Entrando…");IO.execute(()->{try{JSONObject a=auth(this,new JSONObject(request(this,"/auth/v1/token?grant_type=password","POST",new JSONObject().put("email",e).put("password",p),null)));refresh(this);runOnUiThread(this::ui);}catch(Exception ex){report("Não foi possível entrar ou sincronizar. Confira a conta e abra a agenda web.");}});});}button("Abrir CamiQuest web",()->website(this));label("Os widgets mostram informações da sua agenda na tela inicial. Atualização periódica depende do Android; use ↻ para sincronizar imediatamente.",13);}
 void cClear(){getSharedPreferences(STORE,0).edit().clear().commit();}
 @Override public void onCreate(Bundle b){super.onCreate(b);ui();}
}
