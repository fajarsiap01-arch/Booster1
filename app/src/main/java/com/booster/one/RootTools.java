package com.booster.one;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Device-dependent root operations. Never writes arbitrary user supplied shell text. */
public final class RootTools {
    private final SharedPreferences prefs;
    private static final Pattern PACKAGE = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+");
    public RootTools(Context c) { prefs = c.getSharedPreferences("root_session", 0); }
    public static String run(String command) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> { try (InputStream in = p.getInputStream()) { byte[] b = new byte[4096]; int n; while ((n=in.read(b))!=-1) { if(out.size()<262144) out.write(b,0,n); } } catch(IOException ignored) {} });
        reader.start();
        if (!p.waitFor(12, TimeUnit.SECONDS)) { p.destroyForcibly(); throw new IOException("Root command timed out"); }
        reader.join(1000);
        String result=out.toString("UTF-8").trim();
        if(p.exitValue()!=0) throw new IOException(result.isEmpty()?"Root command failed":result);
        return result;
    }
    public static boolean validPackage(String s) { return s!=null && PACKAGE.matcher(s).matches(); }
    public static String fps(String pkg) {
        if(!validPackage(pkg)) return "N/A";
        try {
            String layers=run("dumpsys SurfaceFlinger --list");
            String best=null;
            for(String line:layers.split("\\n")) if(line.contains(pkg) && (line.contains("SurfaceView") || line.contains("BLAST"))) { best=line.trim(); break; }
            if(best==null) return "N/A";
            String quoted="'"+best.replace("'", "'\\''")+"'";
            String[] lines=run("dumpsys SurfaceFlinger --latency "+quoted).split("\\n");
            long first=0,last=0; int count=0;
            for(int i=1;i<lines.length;i++) { String[] a=lines[i].trim().split("\\s+"); if(a.length<3) continue; try {long t=Long.parseLong(a[1]); if(t<=0 || t==Long.MAX_VALUE) continue; if(first==0) first=t; if(t>last){last=t;count++;} } catch(NumberFormatException ignored){} }
            if(count<3 || last<=first) return "N/A";
            return Long.toString(Math.round((count-1)*1e9/(last-first)));
        } catch(Exception e) { return "N/A"; }
    }
    public static String gpu() {
        try { String s=run("cat /sys/class/kgsl/kgsl-3d0/gpubusy"); String[] a=s.split("\\s+"); if(a.length>=2){double busy=Double.parseDouble(a[0]),total=Double.parseDouble(a[1]); if(total>0 && busy>=0 && busy<=total) return Math.round(100*busy/total)+"%";} } catch(Exception ignored) {} return "N/A";
    }
}
