package com.bytefix.ultra;

import android.content.Context;
import android.os.Build;

final class GraphicsProfile {
    static final String[] DEVICES = {"Automatic", "LG K22", "Galaxy S10e", "Galaxy S10", "Galaxy S23 Ultra"};
    static final String[] NAMES = {"Eco", "Balanced", "Ultra", "Eco RX", "Maximum"};
    static int device(Context c) { return c.getSharedPreferences("LauncherActivity",0).getInt("devicePreset",0); }
    static int resolved(Context c) {
        int d=device(c); if(d!=0)return d;
        String m=Build.MODEL.toUpperCase(java.util.Locale.ROOT);
        if(m.contains("K200") || m.contains("K22"))return 1;
        if(m.contains("G970"))return 2;
        if(m.contains("G973"))return 3;
        if(m.contains("S918"))return 4;
        return 0;
    }
    static int recommended(Context c) { int d=resolved(c); return d==1?0:d==4?2:1; }
    static int quality(Context c) { return c.getSharedPreferences("LauncherActivity",0).getInt("performance313",recommended(c)); }
    static int cache(Context c) { int d=resolved(c); return d==1?40:d==4?180:80; }
    static int pageCache(Context c) { return resolved(c)==1?1:resolved(c)==4?5:3; }
    static int cap(Context c) { return resolved(c)==1?30:resolved(c)==2||resolved(c)==3?60:120; }
}
