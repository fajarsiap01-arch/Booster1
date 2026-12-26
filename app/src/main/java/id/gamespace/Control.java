package id.gamespace;
import java.io.*;
import java.util.*;
import java.util.regex.Pattern;
import java.nio.file.*;

/** Runs inside Shizuku's user service, with the privileges of the Shizuku server. */
public class Control extends IControl.Stub {
 private static final Pattern PKG=Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+");
 private boolean valid(String p){return p!=null && PKG.matcher(p).matches();}
 private String run(String... args) throws Exception {
  Process p=new ProcessBuilder(args).redirectErrorStream(true).start();
  StringBuilder b=new StringBuilder();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream()))){String s;while((s=r.readLine())!=null && b.length()<2000000)b.append(s).append('\n');}
  if(!p.waitFor(4,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("timeout");}
  if(p.exitValue()!=0)throw new IOException("exit "+p.exitValue()+" "+b.toString().trim());
  return b.toString().trim();
 }
 public String mode(String pkg,boolean performance){if(!valid(pkg))return "paket tidak valid";try{return run("/system/bin/cmd","game","mode",performance?"performance":"standard",pkg); }catch(Exception e){return e.toString();}}
 public String downscale(String pkg,String scale){if(!valid(pkg)|| !Arrays.asList("0.5","0.6","0.7","0.8","0.9","disable").contains(scale))return "input tidak valid";
  try{return run("/system/bin/cmd","game","set","--mode","performance","--downscale",scale,pkg);}catch(Exception e){return e.toString();}}
 private String read(String p){try{return new String(Files.readAllBytes(Paths.get(p))).trim();}catch(Exception e){return "";}}
 private long lastTs=0; private String lastLayer="";
 public synchronized String sample(String pkg){
  String fps="—",gpu="—",cpu="—";
  try{
   String[] layers=run("/system/bin/dumpsys","SurfaceFlinger","--list").split("\n");
   String layer=""; if(valid(pkg))for(String s:layers)if(s.contains(pkg)&&s.contains("SurfaceView")){layer=s.trim();break;}
   if(!layer.isEmpty()){
    String[] lines=run("/system/bin/dumpsys","SurfaceFlinger","--latency",layer).split("\n");
    TreeSet<Long> ts=new TreeSet<>(); for(int i=1;i<lines.length;i++){String[] v=lines[i].trim().split("\\s+");if(v.length>=3)try{long t=Long.parseLong(v[1]);if(t>0&&t<Long.MAX_VALUE)ts.add(t);}catch(Exception ignored){}}
    if(ts.size()>1){long span=ts.last()-ts.first();if(span>0 && ts.last()!=lastTs){fps=String.format(Locale.US,"%.0f",(ts.size()-1)*1e9/span);lastTs=ts.last();lastLayer=layer;}}
   }
  }catch(Exception ignored){}
  for(String p:new String[]{"/sys/class/kgsl/kgsl-3d0/gpubusy","/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage"}){String v=read(p);try{String[] a=v.split("\\s+");double n=Double.parseDouble(a[0].replace("%",""));double pct=a.length>=2?100*n/Double.parseDouble(a[1]):n;if(pct>=0&&pct<=100){gpu=String.format(Locale.US,"%.0f%%",pct);break;}}catch(Exception ignored){}}
  String freq=read("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq");if(!freq.isEmpty())try{cpu=String.format(Locale.US,"%.0f MHz",Long.parseLong(freq)/1000.0);}catch(Exception ignored){}
  return "FPS "+fps+"  |  GPU "+gpu+"  |  CPU0 "+cpu;
 }
 // Locking requires an actual root Shizuku server and supported writable sysfs.
 // Save original limits before changing them; restore explicitly or on destroy.
 private final LinkedHashMap<String,String> saved=new LinkedHashMap<>();
 private final java.util.concurrent.ScheduledExecutorService timer=java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
 private java.util.concurrent.ScheduledFuture<?> pending;
 private void write(String path,String value)throws Exception{try(FileOutputStream o=new FileOutputStream(path)){o.write(value.getBytes("US-ASCII"));}}
 public synchronized String clocks(boolean lock){
  if(!lock && pending!=null){pending.cancel(false);pending=null;}
  if(!lock){int failed=0;for(String p:new ArrayList<>(saved.keySet()))try{write(p,saved.get(p));saved.remove(p);}catch(Exception e){failed++;}return failed==0?"batas awal dipulihkan":"gagal memulihkan "+failed+" batas";}
  if(android.os.Process.myUid()!=0)return "perlu Shizuku mode root; mode ADB tidak cukup";
  if(!saved.isEmpty())return "pulihkan batas sebelumnya dahulu";
  int count=0;try{
   File[] policies=new File("/sys/devices/system/cpu/cpufreq").listFiles(f->f.getName().startsWith("policy"));
   if(policies!=null)for(File f:policies){String base=f.getPath()+"/";String min=read(base+"scaling_min_freq"),max=read(base+"scaling_max_freq");if(min.isEmpty()||max.isEmpty())continue;String path=base+"scaling_min_freq";saved.put(path,min);write(path,max);count++;}
   File[] dev=new File("/sys/class/kgsl/kgsl-3d0/devfreq").listFiles();
   String base="/sys/class/kgsl/kgsl-3d0/devfreq/";String min=read(base+"min_freq"),max=read(base+"max_freq");if(!min.isEmpty()&&!max.isEmpty()){saved.put(base+"min_freq",min);write(base+"min_freq",max);count++;}
   if(count>0)pending=timer.schedule(()->clocks(false),30,java.util.concurrent.TimeUnit.SECONDS);
   return count==0?"sysfs tidak tersedia":"batas minimum dinaikkan ke maksimum: "+count+" kontrol; thermal tetap aktif";
  }catch(Exception e){String restore=clocks(false);return "gagal: "+e+"; "+restore;}
 }
 public String capabilities(){
  StringBuilder b=new StringBuilder("UID: ").append(android.os.Process.myUid()).append(android.os.Process.myUid()==0?" (root)":" (non-root)");
  b.append("\nKernel: ").append(System.getProperty("os.version"));
  b.append("\nCPU policies:");
  File[] policies=new File("/sys/devices/system/cpu/cpufreq").listFiles(f->f.getName().startsWith("policy"));
  if(policies==null||policies.length==0)b.append(" tidak tersedia");
  else for(File f:policies){String base=f.getPath()+"/";b.append("\n").append(f.getName()).append(" min=").append(read(base+"scaling_min_freq")).append(" max=").append(read(base+"scaling_max_freq")).append(" governor=").append(read(base+"scaling_governor")).append(" writable=").append(new File(base+"scaling_min_freq").canWrite());}
  b.append("\nGPU devfreq:");
  File[] gpu=new File("/sys/class/kgsl/kgsl-3d0/devfreq").listFiles();
  if(gpu!=null){String base="/sys/class/kgsl/kgsl-3d0/devfreq/";b.append(" KGSL min=").append(read(base+"min_freq")).append(" max=").append(read(base+"max_freq")).append(" writable=").append(new File(base+"min_freq").canWrite());}
  else b.append(" KGSL tidak tersedia");
  b.append("\nDevfreq lain (hanya identifikasi):");
  File[] dev=new File("/sys/class/devfreq").listFiles();if(dev!=null)for(File f:dev)b.append("\n").append(f.getName());
  b.append("\nWritable bukan jaminan izin SELinux atau dukungan kernel. Tidak ada perubahan sistem.");
  return b.toString();
 }
 public void destroy(){clocks(false);timer.shutdownNow();System.exit(0);}
}
