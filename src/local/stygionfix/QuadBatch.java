package local.stygionfix;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

/** Gathers consecutive GuiGraphics.blit calls that share a texture and sends them as one draw. Render thread only. */
public final class QuadBatch {
    private static boolean open;
    private static int count;
    static float[] quads=new float[8*256];

    public static void begin(GuiGraphics g) {
        count=0;
        // ImmediatelyFast already batches its HUD pass; leave that path alone.
        open=!g.bufferSource().getClass().getName().contains("HudBatching");
    }
    /** False when the caller must draw normally. */
    public static boolean add(int x,int y,float u,float v,int w,int h,int tw,int th) {
        if (!open) return false;
        if (w==0 || h==0) return true;
        int i=count++*8;
        if (i+8>quads.length) quads=Arrays.copyOf(quads,quads.length*2);
        quads[i]=x; quads[i+1]=x+w; quads[i+2]=y; quads[i+3]=y+h;
        quads[i+4]=u/tw; quads[i+5]=(u+w)/tw; quads[i+6]=v/th; quads[i+7]=(v+h)/th;
        return true;
    }
    public static void end(GuiGraphics g,ResourceLocation texture) {
        if (!open) return;
        open=false;
        if (count==0) return;
        RenderSystem.setShaderTexture(0,texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        var pose=g.pose().last().pose();
        var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        for (int n=0;n<count;n++) {
            int i=n*8; float[] q=quads;
            b.addVertex(pose,q[i],q[i+2],0).setUv(q[i+4],q[i+6]);
            b.addVertex(pose,q[i],q[i+3],0).setUv(q[i+4],q[i+7]);
            b.addVertex(pose,q[i+1],q[i+3],0).setUv(q[i+5],q[i+7]);
            b.addVertex(pose,q[i+1],q[i+2],0).setUv(q[i+5],q[i+6]);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }
}
