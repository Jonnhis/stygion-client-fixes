package local.stygionfix;

import java.util.*;
import java.util.concurrent.locks.Lock;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.*;

/** Creative order lookup hashed by item and components. Guarded by ClientSort's own lock. */
public final class SortIndex {
    private record Key(Item item, DataComponentMap parts) {}
    private static final Map<Key,Integer> exact=new HashMap<>();
    private static final Map<Item,Integer> first=new IdentityHashMap<>();
    public static void build(Collection<ItemStack> stacks, Lock write) {
        long t=System.nanoTime();
        write.lock();
        try {
            exact.clear(); first.clear();
            int i=0;
            for (ItemStack s:stacks) {
                exact.put(new Key(s.getItem(),s.getComponents()),i);
                first.putIfAbsent(s.getItem(),i);
                i++;
            }
        } finally { write.unlock(); }
        System.out.println("[StygionClientFixes] sort order: "+stacks.size()+" stacks in "+(System.nanoTime()-t)/1000000+" ms");
    }
    public static int position(ItemStack s) {
        Integer i=exact.get(new Key(s.getItem(),s.getComponents()));
        if (i==null) i=first.get(s.getItem());
        return i==null ? Integer.MAX_VALUE : i;
    }
}
