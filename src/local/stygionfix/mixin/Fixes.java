package local.stygionfix.mixin;

import local.stygionfix.Settings;
import java.util.*;
import java.util.function.Predicate;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="dev.silvergold.simulatedcoasters.track.CoasterTrackPlacement", remap=false)
abstract class CoasterFix {
    @Unique private static boolean scf$clean;
    @Inject(method={"drawClientPlacementPreview","drawNeighborSmoothPreviewCurves","line"}, at=@At("HEAD"), require=3)
    private static void scf$dirty(CallbackInfo ci) { scf$clean=false; }
    @Inject(method="drawCurvePreviewInner",at=@At("HEAD"))
    private static void scf$curve(CallbackInfoReturnable<Integer> cir) { scf$clean=false; }
    @Inject(method="clearCoasterTrackPlacementPreviewOutlines",at=@At("HEAD"),cancellable=true)
    private static void scf$skip(CallbackInfo ci) {
        if (scf$clean && Settings.on("coasters")) ci.cancel();
    }
    @Inject(method="clearCoasterTrackPlacementPreviewOutlines",at=@At("RETURN"))
    private static void scf$done(CallbackInfo ci) { scf$clean=true; }
}

@Mixin(targets="net.mcreator.create_mf.procedures.TimeToShopProcedureProcedure", remap=false)
abstract class ShopFix {
    @Inject(method="onPlayerTick",at=@At("HEAD"),cancellable=true)
    private static void scf$shop(PlayerTickEvent.Post event, CallbackInfo ci) {
        if (Settings.on("shop") && event.getEntity().level().isClientSide()) ci.cancel();
    }
}

@Mixin(targets="io.redspace.ironsspellbooks.item.curios.CurioBaseItem",remap=false)
abstract class RingFix {
    @Unique private WeakReference<LivingEntity> scf$owner;
    @Unique private int scf$tick;
    @Unique private boolean scf$value;
    @Unique private boolean scf$eligible(LivingEntity who) {
        return who != null && who.level().isClientSide() && who == Minecraft.getInstance().player
            && (Object)this == io.redspace.ironsspellbooks.registries.ItemRegistry.INVISIBILITY_RING.get()
            && Minecraft.getInstance().isSameThread() && Settings.on("curiosRing");
    }
    @Inject(method="isEquippedBy",at=@At("HEAD"),cancellable=true)
    private void scf$read(LivingEntity who, CallbackInfoReturnable<Boolean> cir) {
        if (scf$owner != null && scf$owner.get() == who && who != null
            && who.tickCount == scf$tick && scf$eligible(who)) cir.setReturnValue(scf$value);
    }
    @Inject(method="isEquippedBy",at=@At("RETURN"))
    private void scf$write(LivingEntity who, CallbackInfoReturnable<Boolean> cir) {
        if (scf$eligible(who)) {
            if (scf$owner == null || scf$owner.get() != who) scf$owner = new WeakReference<>(who);
            scf$tick=who.tickCount;
            scf$value=cir.getReturnValueZ();
        }
    }
}

@Mixin(targets="io.redspace.ironsspellbooks.player.ClientPlayerEvents",remap=false)
abstract class SpellFix {
    @Unique private static WeakReference<ClientLevel> scf$world;
    @Unique private static List<WeakReference<Entity>> scf$last;
    @Unique private static AABB scf$area;
    @Unique private static long scf$time;
    // Reuse only the client particle candidates. Casting and cooldown logic still run every tick.
    @Redirect(method="onPlayerTick",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<Entity> scf$scan(ClientLevel level, Entity except, AABB area, Predicate<? super Entity> filter) {
        if (!Settings.on("spellParticles")) return level.getEntities(except,area,filter);
        long now=level.getGameTime();
        if (scf$world==null || scf$world.get()!=level || now<scf$time || now-scf$time>=3
                || scf$area.getCenter().distanceToSqr(area.getCenter())>4) {
            List<Entity> found=level.getEntities(except,area,filter);
            scf$last=new ArrayList<>(found.size());
            for (Entity e:found) scf$last.add(new WeakReference<>(e));
            scf$world=new WeakReference<>(level);
            scf$time=now;
            scf$area=area;
            return found;
        }
        List<Entity> visible=new ArrayList<>(scf$last.size());
        for (WeakReference<Entity> ref:scf$last) {
            Entity e=ref.get();
            if (e!=null && !e.isRemoved() && e!=except && e.level()==level
                    && e.getBoundingBox().intersects(area) && filter.test(e)) visible.add(e);
        }
        return visible;
    }
}

@Mixin(targets="com.leclowndu93150.thaumaturge.client.lighting.NitorDynamicLights",remap=false)
abstract class NitorFix {
    @Unique private static WeakReference<ClientLevel> scf$level;
    @Unique private static boolean scf$alternate;
    @Inject(method="onClientTick",at=@At("HEAD"),cancellable=true)
    private static void scf$light(CallbackInfo ci) {
        if (!Settings.on("nitor")) return;
        ClientLevel level=Minecraft.getInstance().level;
        if (level==null || scf$level==null || level!=scf$level.get()) {
            scf$level=level==null ? null : new WeakReference<>(level);
            scf$alternate=true;
        } else if (!Minecraft.getInstance().isPaused()) {
            scf$alternate=!scf$alternate;
            if (!scf$alternate) ci.cancel();
        }
    }
}

@Mixin(targets="tv.soaryn.xycraft.core.client.render.texture.CloudFX$Ticker",remap=false)
abstract class CloudFix {
    @Unique private boolean scf$skipNext;
    @Inject(method="tickAndUpload",at=@At("HEAD"),cancellable=true)
    private void scf$texture(CallbackInfo ci) {
        if (Settings.on("cloudFX")) {
            scf$skipNext=!scf$skipNext;
            if (!scf$skipNext) { ci.cancel(); return; }
        }
        local.stygionfix.TextureBatch.sprite(true);
    }
    @Inject(method="tickAndUpload",at=@At("RETURN"))
    private void scf$uploaded(CallbackInfo ci) { local.stygionfix.TextureBatch.sprite(false); }
}

@Mixin(targets="snownee.jade.addon.harvest.HarvestToolProvider",remap=false)
abstract class JadeFix {
    @Unique private WeakReference<Player> scf$player;
    @Unique private WeakReference<ItemStack> scf$held;
    @Unique private BlockState scf$state;
    @Unique private BlockPos scf$pos;
    @Unique private int scf$tick;
    @Unique private float scf$progress;
    // Jade only checks whether progress is positive ("unbreakable" label), so 4 ticks of reuse is safe.
    @Redirect(method="appendTooltip(Lsnownee/jade/api/ITooltip;Lsnownee/jade/api/BlockAccessor;Lsnownee/jade/api/config/IPluginConfig;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;getDestroyProgress(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float scf$destroy(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!Settings.on("jadeHarvest")) return state.getDestroyProgress(player,level,pos);
        ItemStack held=player.getMainHandItem();
        int age=player.tickCount-scf$tick;
        if (scf$player==null || scf$player.get()!=player || scf$held.get()!=held || scf$state!=state
                || !pos.equals(scf$pos) || age<0 || age>=4) {
            scf$progress=state.getDestroyProgress(player,level,pos);
            scf$player=new WeakReference<>(player);
            scf$held=new WeakReference<>(held);
            scf$state=state;
            scf$pos=pos.immutable();
            scf$tick=player.tickCount;
        }
        return scf$progress;
    }
}

// Same list, built only when something actually reads it (the craftables page).
@Mixin(targets="dev.emi.emi.screen.EmiScreenManager",remap=false)
abstract class EmiFix {
    @Shadow public static boolean hasSidebarVisible(dev.emi.emi.config.SidebarType type) { throw new AssertionError(); }
    @Redirect(method="updateCraftables",at=@At(value="INVOKE",target="Ldev/emi/emi/api/recipe/EmiPlayerInventory;getCraftables()Ljava/util/List;"))
    private static List<dev.emi.emi.api.stack.EmiIngredient> scf$lazy(dev.emi.emi.api.recipe.EmiPlayerInventory inventory) {
        if (!Settings.on("emiCraftables") || hasSidebarVisible(dev.emi.emi.config.SidebarType.CRAFTABLES)) {
            local.stygionfix.Pending.craftables=null;
            return inventory.getCraftables();
        }
        local.stygionfix.Pending.craftables=inventory;
        return List.of();
    }
}

@Mixin(targets="dev.emi.emi.runtime.EmiSidebars",remap=false)
abstract class EmiListFix {
    @Shadow public static List<dev.emi.emi.api.stack.EmiIngredient> craftables;
    @Inject(method="getStacks",at=@At("HEAD"))
    private static void scf$build(dev.emi.emi.config.SidebarType type, CallbackInfoReturnable<List<?>> cir) {
        var inventory=local.stygionfix.Pending.craftables;
        if (type==dev.emi.emi.config.SidebarType.CRAFTABLES && inventory!=null) {
            local.stygionfix.Pending.craftables=null;
            craftables=inventory.getCraftables();
        }
    }
}

// ClientSort hashed only the item, so variants of one item collided. Same order, proper index.
@Mixin(targets="dev.terminalmc.clientsort.client.order.CreativeSearchOrder",remap=false)
abstract class SortFix {
    @Shadow @Final private static java.util.concurrent.locks.ReadWriteLock stackPositionMapLock;
    @Inject(method="lambda$refreshStackPositionMap$0",at=@At("HEAD"),cancellable=true)
    private static void scf$index(Collection<ItemStack> stacks, CallbackInfo ci) {
        if (Settings.on("clientSort")) {
            local.stygionfix.SortIndex.build(stacks,stackPositionMapLock.writeLock());
            ci.cancel();
        }
    }
    @Inject(method="getPositionUnsafe",at=@At("HEAD"),cancellable=true)
    private static void scf$find(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (Settings.on("clientSort")) cir.setReturnValue(local.stygionfix.SortIndex.position(stack));
    }
}

// More Culling computed shapes for every block state on reload, loading every model. Compute on first use instead.
@Mixin(value=net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase.class,remap=false,priority=2000)
abstract class ShapeFix {
    @Unique private volatile boolean scf$stale;
    @Unique private boolean scf$computing;
    @Dynamic @Inject(method="moreculling$initShapeCache",at=@At("HEAD"),cancellable=true)
    private void scf$defer(CallbackInfo ci) {
        if (!scf$computing && Settings.on("moreCullingLazy")) {
            scf$stale=true;
            ci.cancel();
        }
    }
    @Dynamic @Inject(method="moreculling$getFaceCullingShape",at=@At("HEAD"))
    private void scf$compute(CallbackInfoReturnable<?> cir) {
        if (!scf$stale) return;
        synchronized (this) {
            if (!scf$stale || scf$computing) return;
            scf$computing=true;
            try {
                ((ca.fxco.moreculling.api.blockstate.StateCullingShapeCache)(Object)this).moreculling$initShapeCache();
                scf$stale=false;
            } finally { scf$computing=false; }
        }
    }
}

@Mixin(value=Minecraft.class,remap=false)
abstract class FrameFix {
    @Inject(method="runTick",at=@At("HEAD"))
    private void scf$frame(boolean render, CallbackInfo ci) {
        Minecraft mc=(Minecraft)(Object)this;
        if (mc.level==null && mc.getOverlay()==null && mc.screen!=null) local.stygionfix.TagIndex.start();
        if (Settings.on("frameLog")) local.stygionfix.FrameLog.frame(mc.level!=null && mc.isWindowActive());
    }
    @Inject(method="tick",at=@At("HEAD"))
    private void scf$tickBegin(CallbackInfo ci) { local.stygionfix.FrameLog.tickBegin(); }
    @Inject(method="tick",at=@At("RETURN"))
    private void scf$tickEnd(CallbackInfo ci) { local.stygionfix.FrameLog.tickEnd(); }
}

// Lightload recompresses its class cache on the render thread before the menu. It writes a temp file and swaps it in,
// and stops recording first, so the same work is safe on a background thread.
@Mixin(targets="com.lightload.core.StartupCoordinator",remap=false)
abstract class LightloadFix {
    @Shadow private static void finishEarlyAgentClassCache() { throw new AssertionError(); }
    @Redirect(method="startupCompleted",at=@At(value="INVOKE",target="Lcom/lightload/core/StartupCoordinator;finishEarlyAgentClassCache()V"))
    private static void scf$background() {
        if (!Settings.on("lightloadAsync")) { finishEarlyAgentClassCache(); return; }
        Thread t=new Thread(() -> {
            long start=System.nanoTime();
            finishEarlyAgentClassCache();
            System.out.println("[StygionClientFixes] Lightload cache saved in background in "+(System.nanoTime()-start)/1000000+" ms");
        },"StygionClientFixes-lightload");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}

// Dynamic Crosshair probes every mod file the first time it needs a tag. Answer from the prepared index.
@Mixin(targets="mod.crend.libbamboo.PlatformUtilsNeoforge",remap=false)
abstract class CrosshairFix {
    @Inject(method="getResourcePaths",at=@At("HEAD"),cancellable=true)
    private void scf$indexed(String name, CallbackInfoReturnable<HashSet<java.nio.file.Path>> cir) {
        var found=local.stygionfix.TagIndex.find(name);
        if (found!=null) cir.setReturnValue(found);
    }
}

// Animated sprites were uploaded one by one into an atlas the GPU was still reading, which stalls on Apple's driver.
// Low priority value = applied first, so the batch closes before other mods' RETURN hooks (Iris animates its own atlases there).
@Mixin(value=net.minecraft.client.renderer.texture.TextureAtlas.class,remap=false,priority=500)
abstract class AtlasFix {
    @Inject(method="cycleAnimationFrames",at=@At("HEAD"))
    private void scf$begin(CallbackInfo ci) { local.stygionfix.TextureBatch.begin(); }
    @Inject(method="cycleAnimationFrames",at=@At("RETURN"))
    private void scf$end(CallbackInfo ci) {
        ((net.minecraft.client.renderer.texture.AbstractTexture)(Object)this).bind();
        local.stygionfix.TextureBatch.end();
    }
}

@Mixin(value=net.minecraft.client.renderer.texture.SpriteContents.class,remap=false)
abstract class SpriteFix {
    @Inject(method="upload",at=@At("HEAD"))
    private void scf$enter(CallbackInfo ci) { local.stygionfix.TextureBatch.sprite(true); }
    @Inject(method="upload",at=@At("RETURN"))
    private void scf$leave(CallbackInfo ci) { local.stygionfix.TextureBatch.sprite(false); }
}

@Mixin(value=com.mojang.blaze3d.platform.NativeImage.class,remap=false)
abstract class ImageFix {
    @Shadow @Final private int width;
    @Redirect(method="_upload",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/GlStateManager;_texSubImage2D(IIIIIIIIJ)V"))
    private void scf$send(int target,int level,int x,int y,int w,int h,int format,int type,long pixels,
            int level2,int x2,int y2,int skipX,int skipY,int w2,int h2,boolean blur,boolean clamp,boolean mipmap,boolean autoClose) {
        if (!local.stygionfix.TextureBatch.add(level,x,y,w,h,format,type,pixels,skipX,skipY,width))
            com.mojang.blaze3d.platform.GlStateManager._texSubImage2D(target,level,x,y,w,h,format,type,pixels);
    }
}

// FancyMenu tiles a button with one GPU draw per tile. Its own code still picks the tiles; they are sent together.
@Mixin(targets="de.keksuccino.fancymenu.util.rendering.RenderingUtils",remap=false)
abstract class MenuFix {
    @Unique private static final String scf$TILED="blitNineSlicedTexture(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;IIIIIIIIIIZ)V";
    @Inject(method=scf$TILED,at=@At("HEAD"))
    private static void scf$begin(net.minecraft.client.gui.GuiGraphics g,net.minecraft.resources.ResourceLocation texture,
            int x,int y,int w,int h,int tw,int th,int top,int right,int bottom,int left,boolean stretch,CallbackInfo ci) {
        if (Settings.on("menuBatch") && !stretch) local.stygionfix.QuadBatch.begin(g);
    }
    @Redirect(method=scf$TILED,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private static void scf$tile(net.minecraft.client.gui.GuiGraphics g,net.minecraft.resources.ResourceLocation texture,
            int x,int y,float u,float v,int w,int h,int tw,int th) {
        if (!local.stygionfix.QuadBatch.add(x,y,u,v,w,h,tw,th)) g.blit(texture,x,y,u,v,w,h,tw,th);
    }
    @Inject(method=scf$TILED,at=@At("RETURN"))
    private static void scf$end(net.minecraft.client.gui.GuiGraphics g,net.minecraft.resources.ResourceLocation texture,
            int x,int y,int w,int h,int tw,int th,int top,int right,int bottom,int left,boolean stretch,CallbackInfo ci) {
        local.stygionfix.QuadBatch.end(g,texture);
    }
}

// The cache is read by shader index but was filled by texture id, so it missed and rebuilt the render type every time.
@Mixin(targets="journeymap.client.render.JMRenderTypes",remap=false)
abstract class MapFix {
    @Redirect(method="getRegionTile(Ljourneymap/client/texture/RegionTexture;I)Lnet/minecraft/client/renderer/RenderType;",
        at=@At(value="INVOKE",target="Lit/unimi/dsi/fastutil/ints/Int2ObjectOpenHashMap;put(ILjava/lang/Object;)Ljava/lang/Object;",ordinal=1))
    private static Object scf$key(it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<Object> map,int id,Object type,
            journeymap.client.texture.RegionTexture texture,int shader) {
        return map.put(Settings.on("journeymapCache") ? shader : id,type);
    }
}

// Each half clears and redraws a full-window buffer; an empty half draws only transparent pixels, which the shader discards.
@Mixin(value=mod.crend.dynamiccrosshair.render.CrosshairRenderer.class,remap=false)
abstract class CrosshairDrawFix {
    @Shadow private static void preRenderHalf() {}
    @Shadow private static void postRenderHalf(net.minecraft.client.gui.GuiGraphics g,boolean blend) {}
    @Shadow private static void renderStyles(net.minecraft.client.gui.GuiGraphics g,int x,int y,
        List<mod.crend.dynamiccrosshair.style.CrosshairStyledPart> styles) {}
    @Unique private static boolean scf$drawn;
    @Redirect(method="render",at=@At(value="INVOKE",target="Lmod/crend/dynamiccrosshair/render/CrosshairRenderer;preRenderHalf()V"))
    private static void scf$wait() { if (!Settings.on("crosshairDraw")) preRenderHalf(); }
    @Redirect(method="render",at=@At(value="INVOKE",target="Lmod/crend/dynamiccrosshair/render/CrosshairRenderer;renderStyles(Lnet/minecraft/client/gui/GuiGraphics;IILjava/util/List;)V"))
    private static void scf$fill(net.minecraft.client.gui.GuiGraphics g,int x,int y,
            List<mod.crend.dynamiccrosshair.style.CrosshairStyledPart> styles) {
        boolean always=!Settings.on("crosshairDraw");
        scf$drawn=always || !styles.isEmpty();
        if (!always && scf$drawn) preRenderHalf();
        if (scf$drawn) renderStyles(g,x,y,styles);
    }
    @Redirect(method="render",at=@At(value="INVOKE",target="Lmod/crend/dynamiccrosshair/render/CrosshairRenderer;postRenderHalf(Lnet/minecraft/client/gui/GuiGraphics;Z)V"))
    private static void scf$show(net.minecraft.client.gui.GuiGraphics g,boolean blend) { if (scf$drawn) postRenderHalf(g,blend); }
}

// Full-screen clears and a depth copy ran every frame even with nothing highlighted.
@Mixin(value=dev.latvian.mods.kubejs.client.highlight.HighlightRenderer.class,remap=false)
abstract class HighlightFix {
    @Unique private boolean scf$fresh=true;
    @Unique private boolean scf$idle() {
        var me=(dev.latvian.mods.kubejs.client.highlight.HighlightRenderer)(Object)this;
        return me.mode!=dev.latvian.mods.kubejs.client.highlight.HighlightRenderer.Mode.SCREEN
            && (me.worldChain==null || me.worldChain.renderAnything().isFalse())
            && (me.guiChain==null || me.guiChain.renderAnything().isFalse());
    }
    @Unique private static void scf$main(Minecraft mc) { mc.getMainRenderTarget().bindWrite(false); }
    @Inject(method={"loadPostChains","resizePostChains"},at=@At("RETURN"),require=2)
    private void scf$new(CallbackInfo ci) { scf$fresh=true; }
    @Inject(method="clearBuffers",at=@At("HEAD"),cancellable=true)
    private void scf$clear(Minecraft mc,CallbackInfo ci) {
        if (!scf$fresh && Settings.on("kubejsHighlight") && scf$idle()) { scf$main(mc); ci.cancel(); }
        scf$fresh=false;
    }
    @Inject(method="updateDepth",at=@At("HEAD"),cancellable=true)
    private void scf$depth(Minecraft mc,CallbackInfo ci) {
        if (Settings.on("kubejsHighlight") && scf$idle()) { scf$main(mc); ci.cancel(); }
    }
}

// The whole sky was drawn a second time every frame for Skyweave blocks, even with none in view.
@Mixin(targets="com.hollingsworth.arsnouveau.client.SkyTextureHandler",remap=false)
abstract class SkyFix {
    @Inject(method="renderSky",at=@At("HEAD"),cancellable=true)
    private static void scf$needed(CallbackInfo ci) {
        if (Settings.on("arsSky") && !local.stygionfix.SkyUse.needed()) ci.cancel();
    }
    @Inject(method="setupRenderTarget",at=@At("RETURN"))
    private static void scf$made(CallbackInfo ci) { local.stygionfix.SkyUse.mark(); }
}

@Mixin(targets="com.hollingsworth.arsnouveau.client.registry.ShaderRegistry",remap=false)
abstract class SkyUseFix {
    @Inject(method="lambda$static$1",at=@At("HEAD"))
    private static void scf$read(CallbackInfo ci) { local.stygionfix.SkyUse.mark(); }
}
