package com.booster.one;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;

/** Explicit opt-in session settings. All mutations are journaled before writing. */
public final class Profiles {
 private final SharedPreferences journal;
 public Profiles(Context c){journal=c.getSharedPreferences("restore_journal",0);}
 private static String q(String s){return "'"+s.replace("'","'\\''")+"'";}
 private static String read(String path)throws Exception{return RootTools.run("cat "+q(path)).trim();}
 private void save(String key,String value)throws Exception{if(!journal.contains(key)&&!journal.edit().putString(key,value).commit())throw new Exception("Cannot save restore state");}
 private static void write(String path,String value)throws Exception{RootTools.run("printf '%s' "+q(value)+" > "+q(path));}
 private static long number(String s)throws Exception{long n=Long.parseLong(s.trim());if(n<1)throw new Exception("Invalid frequency");return n;}
 private void lock(String base,String min,String max,String available)throws Exception{
  String lo=base+"/"+min,hi=base+"/"+max;
  long oldLo=number(read(lo)),oldHi=number(read(hi));
  String[] values=read(base+"/"+available).split("\\s+");long target=0;
  for(String v:values)try{long n=number(v);if(n<=oldHi&&n>=oldLo)target=Math.max(target,n);}catch(Exception ignored){}
  if(target==0)throw new Exception("No supported frequency");
  save("file:"+lo,Long.toString(oldLo));save("file:"+hi,Long.toString(oldHi));
  write(lo,Long.toString(target));write(hi,Long.toString(target));
 }
 private void setting(String key,String value)throws Exception{
  String old=RootTools.run("settings get global "+key);save("global:"+key,old);
  RootTools.run("settings put global "+key+" "+q(value));
 }
 public synchronized String apply(String pkg,boolean cpu,boolean gpu,boolean refresh,boolean angle,boolean scale)throws Exception{
  if(!RootTools.validPackage(pkg))throw new Exception("Invalid package");
  if(!journal.getAll().isEmpty())throw new Exception("Restore previous session first");
  if(!RootTools.run("id -u").equals("0"))throw new Exception("Root denied");
  StringBuilder result=new StringBuilder();
  if(cpu){try{String paths=RootTools.run("ls -d /sys/devices/system/cpu/cpufreq/policy* 2>/dev/null");for(String path:paths.split("\\s+"))if(path.matches("/sys/devices/system/cpu/cpufreq/policy[0-9]+"))lock(path,"scaling_min_freq","scaling_max_freq","scaling_available_frequencies");result.append("CPU requested. ");}catch(Exception e){result.append("CPU unsupported/partial. ");}}
  if(gpu){try{lock("/sys/class/kgsl/kgsl-3d0/devfreq","min_freq","max_freq","available_frequencies");result.append("GPU requested. ");}catch(Exception e){result.append("GPU unsupported/partial. ");}}
  if(refresh){try{String modes=RootTools.run("dumpsys display"); java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:fps|refreshRate)\\s*[=:]\\s*([0-9]+(?:\\.[0-9]+)?)").matcher(modes);double best=0;while(m.find()){double n=Double.parseDouble(m.group(1));if(n>=30&&n<=240)best=Math.max(best,n);}if(best==0)throw new Exception();String hz=Double.toString(best);setting("peak_refresh_rate",hz);setting("min_refresh_rate",hz);result.append("Refresh requested. ");}catch(Exception e){result.append("Refresh unsupported. ");}}
  if(angle){try{String pk=RootTools.run("settings get global angle_gl_driver_selection_pkgs"),val=RootTools.run("settings get global angle_gl_driver_selection_values");if(!pk.equals("null")||!val.equals("null"))throw new Exception("Existing ANGLE configuration");setting("angle_gl_driver_selection_pkgs",pkg);setting("angle_gl_driver_selection_values","angle");result.append("ANGLE requested. ");}catch(Exception e){result.append("ANGLE unavailable or existing config preserved. ");}}
  if(scale){try{
   String size=RootTools.run("wm size"); java.util.regex.Matcher physical=java.util.regex.Pattern.compile("Physical size: ([0-9]+)x([0-9]+)").matcher(size);
   if(!physical.find())throw new Exception(); int w=Integer.parseInt(physical.group(1)),h=Integer.parseInt(physical.group(2));
   java.util.regex.Matcher override=java.util.regex.Pattern.compile("Override size: ([0-9]+x[0-9]+)").matcher(size);
   save("wm:size",override.find()?override.group(1):"reset");
   int nw=Math.max(320,(w*3/4)/2*2),nh=Math.max(320,(h*3/4)/2*2);
   RootTools.run("wm size "+nw+"x"+nh);result.append("75% display size requested (system-wide). ");
  }catch(Exception e){result.append("Display size unsupported. ");}}
  return result.toString();
 }
 public synchronized String restore(){int failed=0;Map<String,?> all=journal.getAll();
  // Restore upper bounds before lower bounds, then retry lower bounds if needed.
  List<String> keys=new ArrayList<>(all.keySet());Collections.sort(keys,(a,b)->Integer.compare(order(a),order(b)));
  for(String key:keys){String v=String.valueOf(all.get(key));try{if(key.startsWith("file:"))write(key.substring(5),v);else if(key.equals("wm:size")){if(!v.equals("reset")&&!v.matches("[0-9]+x[0-9]+"))throw new Exception();RootTools.run("wm size "+v);}else if(key.startsWith("global:")){String k=key.substring(7);if(!k.matches("[a-z_]+"))throw new Exception();RootTools.run(v.equals("null")?"settings delete global "+k:"settings put global "+k+" "+q(v));}journal.edit().remove(key).commit();}catch(Exception e){failed++;}}
  return failed==0?"Session settings restored.":"Restore incomplete; retry ("+failed+").";
 }
 private static int order(String k){return k.endsWith("max_freq")?0:k.endsWith("min_freq")?1:2;}
 public boolean pending(){return !journal.getAll().isEmpty();}
}
