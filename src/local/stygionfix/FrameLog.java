package local.stygionfix;

import java.io.PrintWriter;
import java.nio.file.*;
import java.time.LocalTime;
import java.util.*;

/** Records slow frames: how long, how much was tick, and what the render thread was doing. */
public final class FrameLog {
    private static final long SLOW=28_000_000L, SAMPLE_AFTER=14_000_000L;
    private static volatile Thread render;
    private static volatile long start;
    private static volatile boolean active;
    private static long tickStart, tickTime, texTime, texTotal;
    private static int texTicks, texUploads;
    private static boolean batching=true;
    public static boolean batching() { return batching; }
    public static void textures(long nanos,int uploads) { texTime+=nanos; texTotal+=nanos; texUploads+=uploads; }
    private static long tickTotal;
    private static int ticks;
    private static final long[] times=new long[20000];
    private static int count;
    private static long windowStart;
    private static final List<StackTraceElement[]> stacks=new ArrayList<>();
    private static final java.util.concurrent.LinkedBlockingQueue<String> out=new java.util.concurrent.LinkedBlockingQueue<>(2000);

    public static void frame(boolean measuring) {
        long now=System.nanoTime();
        if (render==null) { render=Thread.currentThread(); windowStart=now; startThreads(); }
        long took=now-start;
        List<StackTraceElement[]> seen=null;
        synchronized (stacks) {
            if (active && took>=SLOW && !stacks.isEmpty()) seen=new ArrayList<>(stacks);
            stacks.clear();
            start=now;
        }
        if (active && measuring) {
            if (count<times.length) times[count++]=took;
            if (took>=SLOW) slow(took,seen);
        }
        if (now-windowStart>=60_000_000_000L) { summary(); windowStart=now; }
        active=measuring;
        tickTime=0; ticks=0; texTime=0;
    }
    public static void tickBegin() { tickStart=System.nanoTime(); }
    public static void tickEnd() { long t=System.nanoTime()-tickStart; tickTime+=t; tickTotal+=t; ticks++; texTicks++; }

    private static void slow(long took, List<StackTraceElement[]> seen) {
        StringBuilder b=new StringBuilder(LocalTime.now()+String.format(Locale.ROOT," SLOW %.1f ms tick %.1f ms x%d textures %.1f ms",took/1e6,tickTime/1e6,ticks,texTime/1e6));
        if (seen!=null) for (StackTraceElement[] s:seen) {
            b.append("\n  @");
            for (int i=0;i<Math.min(s.length,45);i++) b.append(i==0?" ":" < ").append(s[i].getClassName()).append('.').append(s[i].getMethodName());
        }
        out.offer(b.toString());
    }
    private static void summary() {
        if (count>=300) {
            long[] a=Arrays.copyOf(times,count);
            Arrays.sort(a);
            long sum=0; for (long v:a) sum+=v;
            out.offer(LocalTime.now()+String.format(Locale.ROOT," SUMMARY frames %d avg %.1f fps low1%% %.1f fps low0.1%% %.1f fps max %.1f ms batch %s tick %.2f ms textures %.2f ms uploads %.0f per tick",
                count,1e9*count/sum,low(a,.01),low(a,.001),a[count-1]/1e6,batching,tickTotal/1e6/Math.max(1,texTicks),texTotal/1e6/Math.max(1,texTicks),(double)texUploads/Math.max(1,texTicks)));
        }
        count=0; texTotal=0; tickTotal=0; texTicks=0; texUploads=0;
        batching=!Settings.on("textureBatchTest") || !batching;
    }
    private static double low(long[] sorted,double part) {
        int n=Math.max(1,(int)(sorted.length*part)); long s=0;
        for (int i=sorted.length-n;i<sorted.length;i++) s+=sorted[i];
        return 1e9*n/s;
    }
    private static void startThreads() {
        Thread sampler=new Thread(() -> {
            while (true) try {
                Thread.sleep(4);
                long s=start;
                if (!active || System.nanoTime()-s<SAMPLE_AFTER) continue;
                StackTraceElement[] st=render.getStackTrace();
                synchronized (stacks) { if (start==s && stacks.size()<40) stacks.add(st); }
            } catch (InterruptedException e) { return; }
        },"StygionClientFixes-sampler");
        Thread writer=new Thread(() -> {
            try (PrintWriter w=new PrintWriter(Files.newBufferedWriter(Path.of("logs/stygionclientfixes-frames.log")))) {
                while (true) { w.println(out.take()); if (out.isEmpty()) w.flush(); }
            } catch (Exception e) { System.err.println("[StygionClientFixes] frame log stopped: "+e); }
        },"StygionClientFixes-writer");
        sampler.setDaemon(true); writer.setDaemon(true);
        writer.setPriority(Thread.MIN_PRIORITY);
        sampler.start(); writer.start();
    }
}
