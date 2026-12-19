package cycle;

public final class Rules {
    public static final String[] NAMES={"fall","winter","spring","summer"};
    public static int phase(long time,int days,String override) {
        long span=24000L*Math.clamp(days,1,365);
        for(int i=0;i<4;i++) if(NAMES[i].equals(override)) return i*16+12;
        return (int)(Math.floorMod(time,4*span)*16/span);
    }
    public static int color(int phase,int y,boolean grass,int vanilla) {
        if(phase<0) return vanilla;
        int season=phase/16, step=phase%16;
        if(grass) return season==3 ? blend(vanilla,0xd4b453,step+1) : vanilla;
        if(season==1) return 0x908578;
        if(season==2) return blend(0x908578,vanilla,step+1);
        if(season==3) return vanilla;
        int warmth=step*14+y-204;
        return blend(vanilla,y%5==0?0xc44a21:0xe79528,Math.clamp(warmth/3,0,16));
    }
    static int blend(int a,int b,int k) {
        int out=0;
        for(int i=0;i<24;i+=8)
            out|=((((a>>i)&255)*(16-k)+((b>>i)&255)*k)/16)<<i;
        return out;
    }
    public static boolean slide(int y,int layers,int otherY,int otherLayers) {
        return slide(y,layers,otherY,otherLayers,2);
    }
    public static boolean slide(int y,int layers,int otherY,int otherLayers,int gap) {
        return (y-otherY)*8+layers-otherLayers>=gap;
    }
}
