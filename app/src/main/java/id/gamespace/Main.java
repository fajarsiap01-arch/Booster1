package id.gamespace;
import android.app.*;import android.os.*;import android.content.*;import android.content.pm.*;import android.graphics.drawable.*;import android.provider.Settings;import android.net.Uri;import android.view.*;import android.widget.*;import rikka.shizuku.Shizuku;import java.util.*;import java.util.concurrent.*;
public class Main extends Activity {
 static final int BG=0xff080d16,PANEL=0xff172234,ACC=0xffff4c32,WHITE=0xfff2f4fa;
 static final String PREF="space"; LinearLayout root,body; IControl control; String selected=""; int tab=0; final ExecutorService io=Executors.newSingleThreadExecutor();
 final Shizuku.OnBinderReceivedListener received=()->runOnUiThread(()->refresh());
 final Shizuku.OnBinderDeadListener dead=()->runOnUiThread(()->{control=null;refresh();});
 final Shizuku.OnRequestPermissionResultListener result=(c,g)->{if(c==41)runOnUiThread(()->{if(g==0)bind();else refresh();});};
 final ServiceConnection conn=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){control=IControl.Stub.asInterface(b);runOnUiThread(()->refresh());}public void onServiceDisconnected(ComponentName n){control=null;runOnUiThread(()->refresh());}};
 Shizuku.UserServiceArgs args(){return new Shizuku.UserServiceArgs(new ComponentName(this,Control.class)).daemon(false).processNameSuffix("control").version(2);}
 void bind(){try{Shizuku.bindUserService(args(),conn);}catch(Exception e){toast(e.toString());}}
 public void onCreate(Bundle b){super.onCreate(b);android.content.SharedPreferences auto=getSharedPreferences(PREF,0);if(!auto.contains("auto_adapt"))auto.edit().putBoolean("auto_adapt",true).apply();selected=getSharedPreferences(PREF,0).getString("pkg","");getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);Shizuku.addBinderReceivedListenerSticky(received);Shizuku.addBinderDeadListener(dead);Shizuku.addRequestPermissionResultListener(result);refresh();}
 public void onDestroy(){Shizuku.removeBinderReceivedListener(received);Shizuku.removeBinderDeadListener(dead);Shizuku.removeRequestPermissionResultListener(result);if(control!=null)try{Shizuku.unbindUserService(args(),conn,true);}catch(Exception ignored){}io.shutdownNow();super.onDestroy();}
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);} void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
 TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));t.setTextColor(WHITE);t.setPadding(dp(12),dp(10),dp(12),dp(10));return t;}
 void btn(LinearLayout p,String s,Runnable action){TextView t=label(s,16);t.setBackground(shape(PANEL,12));t.setMinHeight(dp(52));t.setGravity(19);t.setCompoundDrawablesWithIntrinsicBounds(0,0,android.R.drawable.ic_media_next,0);LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);l.setMargins(0,dp(4),0,dp(4));p.addView(t,l);t.setOnClickListener(v->action.run());}
 interface Op{String go(IControl c)throws Exception;}
 void call(Op op){IControl c=control;if(c==null){toast("Hubungkan Shizuku dahulu");return;}io.execute(()->{String s;try{s=op.go(c);if(s==null||s.isEmpty())s="Perintah selesai";}catch(Exception e){s=e.toString();}String msg=s;runOnUiThread(()->toast(msg));});}
 void refresh(){if(isFinishing()||isDestroyed())return;root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);root.setPadding(dp(14),dp(10),dp(14),dp(8));setContentView(root);LinearLayout hero=new LinearLayout(this);hero.setOrientation(1);GradientDrawable hd=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff263c58,0xff121d2e,0xff321b26});hd.setCornerRadius(dp(18));hero.setBackground(hd);hero.setPadding(dp(12),dp(4),dp(12),dp(8));root.addView(hero);TextView eyebrow=label("GS  /  PERFORMANCE SUITE",12);eyebrow.setTextColor(0xffff8069);hero.addView(eyebrow);TextView title=label("GAME SPACE",30);title.setTypeface(android.graphics.Typeface.create("sans-serif-black",1));hero.addView(title);ScrollView sc=new ScrollView(this);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));body=new LinearLayout(this);body.setOrientation(1);sc.addView(body);
 if(tab==0){boolean alive=false,allowed=false;try{alive=Shizuku.pingBinder();allowed=alive&&Shizuku.checkSelfPermission()==0;}catch(Exception ignored){}body.addView(label("01  /  DASHBOARD",20));btn(body,"Diagnostik perangkat",()->diagnostics());btn(body,"Auto adaptasi perangkat",()->autoSetup());btn(body,"Deteksi kemampuan CPU / GPU / kernel",()->{IControl c=control;if(c==null){toast("Hubungkan Shizuku dahulu");return;}io.execute(()->{String report;try{report=c.capabilities();}catch(Exception e){report=e.toString();}final String msg=report;runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Kemampuan perangkat").setMessage(msg).setPositiveButton("Tutup",null).show());});});btn(body,"Pengaturan layar sistem",()->{try{startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));}catch(Exception e){toast("Pengaturan tidak tersedia");}});body.addView(label(control!=null?"Shizuku • service terhubung":allowed?"Shizuku • siap dihubungkan":alive?"Shizuku • izin diperlukan":"Shizuku • offline",17));btn(body,"Hubungkan Shizuku",()->{try{if(!Shizuku.pingBinder()){toast("Jalankan Shizuku dahulu");return;}if(Shizuku.checkSelfPermission()!=0)Shizuku.requestPermission(41);else bind();}catch(Exception e){toast(e.toString());}});body.addView(label("Game: "+(selected.isEmpty()?"belum dipilih":selected),17));btn(body,"Pilih game",()->{tab=1;refresh();});if(!selected.isEmpty()){String p=selected;btn(body,"Profil game",()->profile(p));btn(body,"Reset profil game",()->resetProfile(p));btn(body,"Buka game dengan profil",()->launchProfile(p));btn(body,"Buka game biasa",()->launch(p));btn(body,"Mode performance",()->call(c->c.mode(p,true)));btn(body,"Mode standard",()->call(c->c.mode(p,false)));btn(body,"Skala render game",()->scale(p));}}
 else if(tab==1){body.addView(label("02  /  LIBRARY",22));Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);List<ResolveInfo> list=getPackageManager().queryIntentActivities(i,0);list.sort(Comparator.comparing(x->x.loadLabel(getPackageManager()).toString()));for(ResolveInfo a:list){String p=a.activityInfo.packageName;if(p.equals(getPackageName()))continue;btn(body,a.loadLabel(getPackageManager())+"  ·  "+p,()->{selected=p;getSharedPreferences(PREF,0).edit().putString("pkg",p).apply();tab=0;refresh();});}}
 else if(tab==2){body.addView(label("03  /  OVERLAY & MONITOR",21));btn(body,"Izinkan overlay",()->{if(!Settings.canDrawOverlays(this))startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));else toast("Izin aktif");});btn(body,"Tampilkan monitor",()->{if(!Settings.canDrawOverlays(this)){toast("Izin overlay diperlukan");return;}startService(new Intent(this,Overlay.class));});btn(body,"Tutup monitor",()->stopService(new Intent(this,Overlay.class)));body.addView(label("FPS dan GPU ditampilkan jika driver menyediakan data. — berarti tidak tersedia.",14));}
 else {body.addView(label("04  /  KONTROL FREKUENSI",21));body.addView(label("Memerlukan Shizuku root. Menaikkan batas minimum CPU/GPU ke maksimum yang diizinkan kernel dapat meningkatkan panas dan konsumsi daya. Batas termal tidak diubah.",15));btn(body,"Kunci sementara (30 detik)",()->new AlertDialog.Builder(this).setMessage("Jalankan selama 30 detik? Hentikan jika perangkat panas.").setNegativeButton("Batal",null).setPositiveButton("Jalankan",(d,w)->call(c->c.clocks(true))).show());btn(body,"Pulihkan batas awal",()->call(c->c.clocks(false)));}
 LinearLayout nav=new LinearLayout(this);root.addView(nav);String[] names={"Home","Game","Overlay","Clock"};for(int j=0;j<names.length;j++){final int k=j;TextView t=label(names[j],13);t.setGravity(17);t.setBackground(shape(j==tab?ACC:PANEL,10));t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);nav.addView(t,new LinearLayout.LayoutParams(0,dp(46),1));t.setOnClickListener(v->{tab=k;refresh();});}}
 void diagnostics(){
 StringBuilder b=new StringBuilder();
 b.append("Android ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT);
 b.append("\nPerangkat: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL);
 b.append("\nOverlay: ").append(Settings.canDrawOverlays(this)?"diizinkan":"belum diizinkan");
 try{boolean alive=Shizuku.pingBinder();b.append("\nShizuku: ").append(alive?(Shizuku.checkSelfPermission()==0?"izin aktif":"izin diperlukan"):"offline");}catch(Exception e){b.append("\nShizuku: tidak tersedia");}
 b.append("\nService: ").append(control==null?"belum terhubung":"terhubung");
 android.view.Display display=getWindowManager().getDefaultDisplay();
 b.append("\nRefresh aktif: ").append(display.getRefreshRate()).append(" Hz");
 b.append("\nMode layar: ");for(android.view.Display.Mode m:display.getSupportedModes())b.append(Math.round(m.getRefreshRate())).append("Hz ");
 b.append("\nGame: ").append(selected.isEmpty()?"belum dipilih":selected);
 new AlertDialog.Builder(this).setTitle("Diagnostik perangkat").setMessage(b.toString()).setPositiveButton("Tutup",null).show();
 }
 void resetProfile(String p){
 new AlertDialog.Builder(this).setTitle("Reset profil?").setMessage("Hapus pilihan mode dan skala tersimpan untuk game ini. Tidak mengubah data game.").setNegativeButton("Batal",null).setPositiveButton("Reset",(d,w)->{getSharedPreferences(PREF,0).edit().remove("profile:"+p).remove("scale:"+p).apply();toast("Profil lokal direset");}).show();
 }
 boolean autoPerformance(){
 android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
 android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(mi);
 android.os.PowerManager pm=(android.os.PowerManager)getSystemService(POWER_SERVICE);
 if(pm.isPowerSaveMode())return false;
 if(Build.VERSION.SDK_INT>=29 && pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_MODERATE)return false;
 return !am.isLowRamDevice() && mi.totalMem>=6L*1024*1024*1024 && Runtime.getRuntime().availableProcessors()>=4;
 }
 void autoSetup(){
 SharedPreferences pref=getSharedPreferences(PREF,0);
 android.view.Display d=getWindowManager().getDefaultDisplay();
 boolean overlay=Settings.canDrawOverlays(this);
 boolean service=control!=null;
 
 String report="Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\\n"+Build.MANUFACTURER+" "+Build.MODEL+
 "\\nHeap class: "+((android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryClass()+" MB (batas heap aplikasi)"+
 "\\nLayar aktif: "+Math.round(d.getRefreshRate())+" Hz"+
 "\\nOverlay: "+(overlay?"diizinkan":"butuh izin")+
 "\\nShizuku service: "+(service?"terhubung":"belum terhubung")+
 "\\nMode aman: tidak mengubah frekuensi, resolusi global, atau batas termal."+
 "\\nProfil otomatis: "+(autoPerformance()?"Performance":"Standard")+"; skala bawaan. Profil manual tetap diprioritaskan.";
 pref.edit().putBoolean("auto_adapt",true).putString("device_report",report).apply();
 new AlertDialog.Builder(this).setTitle("Adaptasi perangkat").setMessage(report).setNegativeButton("Tutup",null).setNeutralButton("Matikan otomatis",(dialog,w)->pref.edit().putBoolean("auto_adapt",false).apply()).show();
 }
 void launch(String p){Intent i=getPackageManager().getLaunchIntentForPackage(p);if(i!=null)startActivity(i);else toast("Game tidak ditemukan");}
 void profile(String p){
 SharedPreferences pref=getSharedPreferences(PREF,0);
 String key="profile:"+p, skey="scale:"+p;
 String[] modes={"Standard","Performance"};
 new AlertDialog.Builder(this).setTitle("Profil game").setSingleChoiceItems(modes,pref.getBoolean(key,false)?1:0,(d,w)->{pref.edit().putBoolean(key,w==1).apply();d.dismiss();scaleProfile(p);}).setNegativeButton("Batal",null).show();
 }
 void scaleProfile(String p){
 String[] scales={"default","0.9","0.8","0.7","0.6","0.5"};
 SharedPreferences pref=getSharedPreferences(PREF,0);
 String key="scale:"+p;
 new AlertDialog.Builder(this).setTitle("Skala render profil").setSingleChoiceItems(scales,Arrays.asList(scales).indexOf(pref.getString(key,"default")),(d,w)->{pref.edit().putString(key,scales[w]).apply();d.dismiss();toast("Profil disimpan");}).setNegativeButton("Batal",null).show();
 }
 void launchProfile(String p){
 IControl c=control;if(c==null){toast("Hubungkan Shizuku dahulu atau gunakan Buka game biasa");return;}
 SharedPreferences pref=getSharedPreferences(PREF,0);
 boolean performance=pref.getBoolean("profile:"+p,pref.getBoolean("auto_adapt",true)&&autoPerformance());
 String scale=pref.getString("scale:"+p,"default");
 io.execute(()->{String error=null;try{
 String a=c.mode(p,performance);if(a!=null&&!a.isEmpty())error=a;
 if(error==null&&!scale.equals("default")){String b=c.downscale(p,scale);if(b!=null&&!b.isEmpty())error=b;}
 }catch(Exception e){error=e.toString();}
 final String msg=error;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;if(msg!=null){new AlertDialog.Builder(this).setTitle("Profil tidak diterapkan").setMessage(msg).setNegativeButton("Batal",null).setPositiveButton("Buka biasa",(d,w)->launch(p)).show();}else launch(p);});});
 }
 void scale(String p){String[] s={"0.5","0.6","0.7","0.8","0.9","disable"};new AlertDialog.Builder(this).setTitle("Skala render (dukungan OEM)").setItems(s,(d,w)->call(c->c.downscale(p,s[w]))).show();}
}
