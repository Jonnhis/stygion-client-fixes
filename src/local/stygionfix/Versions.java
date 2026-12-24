package local.stygionfix;

import java.util.*;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;

/** Applies each fix only when its mod is installed in the version it was tested with. */
public final class Versions implements IMixinConfigPlugin {
    private static final Map<String,String[]> TESTED=new HashMap<>();
    private static void fix(String mod,String version,String... mixins) { for (String m:mixins) TESTED.put(m,new String[]{mod,version}); }
    static {
        fix("simulatedcoasters","0.1.6","CoasterFix");
        fix("create_mf","1.0.1-overhauled","ShopFix");
        fix("irons_spellbooks","1.21.1-3.16.4","RingFix","SpellFix");
        fix("thaumaturge","1.1.1","NitorFix");
        fix("xycraft_core","0.7.53","CloudFix");
        fix("jade","15.10.6","JadeFix");
        fix("emi","1.1.24","EmiFix","EmiListFix");
        fix("clientsort","3.89.2","SortFix");
        fix("moreculling","1.0.11","ShapeFix");
        fix("dynamiccrosshair","9.11","CrosshairDrawFix");
        fix("libbamboo","2.25","CrosshairFix");
        fix("lightload","1.0.1fix","LightloadFix");
        fix("fancymenu","3.11.1","MenuFix");
        fix("journeymap","1.21.1-6.0.11","MapFix");
        fix("kubejs","2101.7.2-build.381","HighlightFix");
        fix("ars_nouveau","5.14.0","SkyFix","SkyUseFix");
    }
    @Override public boolean shouldApplyMixin(String target,String mixin) {
        String[] want=TESTED.get(mixin.substring(mixin.lastIndexOf('.')+1));
        if (want==null) return true;
        var file=LoadingModList.get().getModFileById(want[0]);
        if (file==null) return false;
        String have=file.versionString();
        if (have.equals(want[1]) || have.startsWith(want[1]+"+") || Settings.on("anyVersion")) return true;
        System.out.println("[StygionClientFixes] "+mixin+" skipped: "+want[0]+" is "+have+", tested with "+want[1]);
        return false;
    }
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine,Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target,ClassNode node,String mixin,IMixinInfo info) {}
    @Override public void postApply(String target,ClassNode node,String mixin,IMixinInfo info) {}
}
