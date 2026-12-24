package local.stygionfix;

import java.nio.file.*;
import java.util.*;
import net.neoforged.fml.ModList;

/** Every data/<namespace>/tags file in the installed mods, listed once in the background. */
public final class TagIndex {
    private static volatile Map<String,List<Path>> files;
    private static boolean started;
    public static void start() {
        if (started) return;
        started=true;
        if (!Settings.on("crosshairTags")) return;
        Thread t=new Thread(() -> {
            long begin=System.nanoTime();
            try {
                Map<String,List<Path>> found=new HashMap<>();
                for (var info:ModList.get().getModFiles()) {
                    Path data=info.getFile().findResource("data");
                    if (!Files.isDirectory(data)) continue;
                    List<Path> spaces;
                    try (var s=Files.list(data)) { spaces=s.toList(); }
                    for (Path space:spaces) {
                        Path tags=space.resolve("tags");
                        if (!Files.isDirectory(tags)) continue;
                        try (var s=Files.walk(tags)) {
                            for (Path p:(Iterable<Path>)s::iterator) {
                                String key="data/"+data.relativize(p).toString().replace('\\','/');
                                if (key.endsWith(".json")) found.computeIfAbsent(key,k -> new ArrayList<>(1)).add(p);
                            }
                        }
                    }
                }
                files=found;
                System.out.println("[StygionClientFixes] tag index: "+found.size()+" files in "+(System.nanoTime()-begin)/1000000+" ms");
            } catch (Exception e) {
                System.err.println("[StygionClientFixes] tag index unavailable, using the original lookup: "+e);
            }
        },"StygionClientFixes-tags");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
    /** Null when the original lookup should run. */
    public static HashSet<Path> find(String name) {
        Map<String,List<Path>> all=files;
        if (all==null || !name.startsWith("data/") || !name.contains("/tags/")) return null;
        return new HashSet<>(all.getOrDefault(name,List.of()));
    }
}
