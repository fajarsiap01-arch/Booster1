package com.booster.one;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class OverlayService extends Service {
 WindowManager wm; View bubble, panel, cross; Handler handler=new Handler(Looper.getMainLooper()); TextView stats; boolean expanded=false; SharedPreferences prefs;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 public IBinder onBind(Intent i){return null;}
 WindowManager.LayoutParams params(int w,int h,int flags,int gravity){return new WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT){{this.gravity=gravity;}};}
 public int onStartCommand(Intent i,int flags,int id){if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY;}if(bubble!=null)return START_NOT_STICKY;wm=(WindowManager)getSystemService(WINDOW_SERVICE);prefs=getSharedPreferences("booster",0);
 bubble=new TextView(this);((TextView)bubble).setText("  B  ");((TextView)bubble).setTextColor(-1);bubble.setBackgroundColor(0xff9d1429);WindowManager.LayoutParams bp=params(-2,-2,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,Gravity.TOP|Gravity.START);bp.y=dp(120);try{wm.addView(bubble,bp);}catch(Exception e){bubble=null;stopSelf();return START_NOT_STICKY;}
 bubble.setOnClickListener(v->toggle());if(prefs.getBoolean("cross",false)){cross=new Cross(this);try{wm.addView(cross,params(-1,-1,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,Gravity.CENTER));}catch(Exception e){cross=null;}}handler.post(tick);return START_NOT_STICKY;}
 void toggle(){if(panel!=null){remove(panel);panel=null;stats=null;return;}LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(12),dp(14),dp(12));box.setBackgroundColor(0xf0200b13);stats=new TextView(this);stats.setTextColor(-1);stats.setTextSize(16);box.addView(stats);Button close=new Button(this);close.setText("Tutup overlay");box.addView(close);close.setOnClickListener(v->stopSelf());panel=box;try{wm.addView(panel,params(dp(230),-2,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,Gravity.CENTER));}catch(Exception e){panel=null;stats=null;}}
 Runnable tick=new Runnable(){public void run(){if(stats!=null){Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));int level=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_SCALE,-1);String battery=level>=0&&scale>0?(level*100/scale)+"%":"N/A";stats.setText("GAMESPACE\nBattery: "+battery+"\nTime: "+new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date())+"\nFPS: N/A\nGPU: N/A");}handler.postDelayed(this,1000);}};
 void remove(View v){if(v!=null&&wm!=null)try{wm.removeView(v);}catch(Exception ignored){}}
 public void onDestroy(){handler.removeCallbacks(tick);remove(panel);remove(cross);remove(bubble);panel=cross=bubble=null;super.onDestroy();}
 class Cross extends View {Paint p=new Paint(1);Cross(Context c){super(c);}protected void onDraw(Canvas c){float x=getWidth()/2f,y=getHeight()/2f;float r=dp(prefs.getInt("size",24))/2f;p.setColor(prefs.getInt("color",0xffff354b));p.setAlpha(Math.round(255*prefs.getInt("alpha",80)/100f));p.setStrokeWidth(dp(2));c.drawLine(x-r,y,x+r,y,p);c.drawLine(x,y-r,x,y+r,p);}}
}
