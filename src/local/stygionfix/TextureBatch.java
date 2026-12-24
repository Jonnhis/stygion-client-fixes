package local.stygionfix;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

/** Collects one atlas tick's sprite uploads and sends them through a single pixel buffer. Render thread only. */
public final class TextureBatch {
    private static final int PBO=GL21.GL_PIXEL_UNPACK_BUFFER;
    private static boolean open, sprite;
    private static long began, memory;
    private static int capacity, used, count, buffer;
    private static int[] rects=new int[6*256];

    public static void begin() {
        began=System.nanoTime();
        used=0; count=0; sprite=false;
        open=Settings.on("textureBatch") && FrameLog.batching();
    }
    public static void sprite(boolean inside) { sprite=inside; }

    /** False when the caller must upload normally. */
    public static boolean add(int level,int x,int y,int w,int h,int format,int type,long pixels,int skipX,int skipY,int imageWidth) {
        if (!open || !sprite || format!=GL11.GL_RGBA || type!=GL11.GL_UNSIGNED_BYTE || pixels==0 || w<=0 || h<=0) return false;
        int size=w*h*4;
        if (used+size>capacity) {
            int next=Math.max(used+size,Math.max(1<<20,capacity*2));
            memory=MemoryUtil.nmemReallocChecked(memory,next);
            capacity=next;
        }
        long from=pixels+4L*(skipX+(long)skipY*imageWidth);
        for (int row=0;row<h;row++) MemoryUtil.memCopy(from+4L*row*imageWidth,memory+used+4L*row*w,4L*w);
        if (count*6+6>rects.length) rects=java.util.Arrays.copyOf(rects,rects.length*2);
        int i=count++*6;
        rects[i]=level; rects[i+1]=x; rects[i+2]=y; rects[i+3]=w; rects[i+4]=h; rects[i+5]=used;
        used+=size;
        return true;
    }
    /** The atlas must be bound. */
    public static void end() {
        open=false; sprite=false;
        if (count>0) {
            if (buffer==0) buffer=GL15.glGenBuffers();
            GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH,0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS,0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS,0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT,4);
            GlStateManager._glBindBuffer(PBO,buffer);
            try {
                GL15.nglBufferData(PBO,used,memory,GL15.GL_STREAM_DRAW);
                for (int n=0;n<count;n++) {
                    int i=n*6;
                    GlStateManager._texSubImage2D(GL11.GL_TEXTURE_2D,rects[i],rects[i+1],rects[i+2],rects[i+3],rects[i+4],GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,rects[i+5]);
                }
            } finally { GlStateManager._glBindBuffer(PBO,0); }
        }
        FrameLog.textures(System.nanoTime()-began,count);
    }
}
