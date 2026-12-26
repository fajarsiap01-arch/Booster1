package com.booster.one;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
 LinearLayout root, list; SharedPreferences prefs; static final int RED=0xffff354b, WHITE=0xfff7eeee;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 GradientDrawable bg(int a,int b,int radius){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});g.setCornerRadius(dp(radius));return g;}
 TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(WHITE);t.setPadding(dp(12),dp(10),dp(12),dp(10));return t;}
 void button(LinearLayout p,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setTextColor(WHITE);b.setAllCaps(false);b.setBackground(bg(0xff8e1426,0xff350c15,14));p.addView(b,-1,dp(52));b.setOnClickListener(v->r.run());}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("booster",0);home();}
 void home(){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(18),dp(16),dp(16));root.setBackground(bg(0xff390b16,0xff09090d,0));setContentView(root);
 TextView title=label("BOOSTER  /  ONE",28);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);root.addView(title);root.addView(label("GameSpace • Android",14));
 button(root,"+ Tambah game",()->choose());button(root,"Pengaturan GameSpace",()->settings());
 ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);refresh();}
 void refresh(){list.removeAllViews();Set<String> saved=new HashSet<>(prefs.getStringSet("games",Collections.emptySet()));if(saved.isEmpty())list.addView(label("Belum ada game. Tambahkan game dari daftar aplikasi.",16));for(String pkg:saved){try{ApplicationInfo a=getPackageManager().getApplicationInfo(pkg,0);LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackground(bg(0xff40141e,0xff1a1015,16));card.setPadding(dp(8),dp(8),dp(8),dp(8));list.addView(card);card.addView(label(getPackageManager().getApplicationLabel(a).toString(),19));button(card,"Launch",()->launch(pkg));button(card,"Hapus",()->{saved.remove(pkg);prefs.edit().putStringSet("games",new HashSet<>(saved)).apply();refresh();});}catch(Exception ignored){}}}
 void choose(){List<ResolveInfo> apps=getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);apps.removeIf(a->a.activityInfo.packageName.equals(getPackageName()));apps.sort(Comparator.comparing(a->a.loadLabel(getPackageManager()).toString()));String[] names=new String[apps.size()];for(int i=0;i<names.length;i++)names[i]=apps.get(i).loadLabel(getPackageManager()).toString();new AlertDialog.Builder(this).setTitle("Pilih game").setItems(names,(d,i)->{Set<String> s=new HashSet<>(prefs.getStringSet("games",Collections.emptySet()));s.add(apps.get(i).activityInfo.packageName);prefs.edit().putStringSet("games",s).apply();refresh();}).show();}
 void launch(String pkg){Intent i=getPackageManager().getLaunchIntentForPackage(pkg);if(i==null){Toast.makeText(this,"Game tidak ditemukan",0).show();return;}if(Settings.canDrawOverlays(this))startService(new Intent(this,OverlayService.class));else Toast.makeText(this,"Aktifkan izin overlay di pengaturan",1).show();TextView splash=label("BOOSTER ONE",28);splash.setGravity(17);splash.setBackground(bg(0xff8e1426,0xff09090d,0));setContentView(splash);splash.setAlpha(0);splash.animate().alpha(1).setDuration(250).start();splash.postDelayed(()->{try{startActivity(i);}catch(Exception e){home();}},450);}
 void settings(){LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(dp(16),dp(16),dp(16),dp(16));p.setBackground(bg(0xff390b16,0xff09090d,0));setContentView(p);button(p,"Izin overlay",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));Switch cross=new Switch(this);cross.setText("Crosshair");cross.setTextColor(WHITE);cross.setChecked(prefs.getBoolean("cross",false));p.addView(cross);cross.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean("cross",c).apply());seek(p,"Ukuran", "size",8,64,24);seek(p,"Opasitas", "alpha",10,100,80);button(p,"Warna crosshair",()->{String[] n={"Merah","Putih","Hijau","Biru"};int[] c={0xffff354b,0xffffffff,0xff00ff66,0xff33aaff};new AlertDialog.Builder(this).setItems(n,(d,i)->prefs.edit().putInt("color",c[i]).apply()).show();});button(p,"Hentikan overlay",()->stopService(new Intent(this,OverlayService.class)));button(p,"Kembali",()->home());}
 void seek(LinearLayout p,String name,String key,int min,int max,int def){p.addView(label(name,16));SeekBar s=new SeekBar(this);s.setMax(max-min);s.setProgress(prefs.getInt(key,def)-min);p.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean u){prefs.edit().putInt(key,v+min).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}
 @Override protected void onResume(){super.onResume();if(prefs!=null && root!=null && root.getParent()==null)home();}
}
