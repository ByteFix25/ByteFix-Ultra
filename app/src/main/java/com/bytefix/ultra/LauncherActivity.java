package com.bytefix.ultra;

import android.app.Activity;
import android.os.Bundle;
import android.os.BatteryManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.text.TextWatcher;
import android.text.Editable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Comparator;

public class LauncherActivity extends Activity {

    private final int BG = 0xFF000000;
    private final int CARD = 0xFF292929;
    private final int TEXT = 0xFFFFFFFF;
    private final int MUTED = 0xFFAAAAAA;
    private final int ACCENT = 0xFF65B9FF;

    private final android.util.LruCache<String, Bitmap> iconCache = new android.util.LruCache<>(100);
    private int style = 0, iconSize = 66, rounding = 46;
    private int performance = 0;
    private int generation = 0;
    private final java.util.concurrent.ExecutorService iconWorker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.Map<String,java.util.List<java.lang.ref.WeakReference<ImageView>>> waiting = new java.util.HashMap<>();
    private void invalidateIcons() {
        generation++; waiting.clear(); iconCache.evictAll(); originals.evictAll();
    }
    private void requestIcon(ImageView view, ResolveInfo app, String key, String name) {
        Bitmap hit=iconCache.get(key);
        if(hit!=null){view.setImageBitmap(hit);return;}
        view.setImageDrawable(new android.graphics.drawable.ColorDrawable(0xFF292929));
        java.util.List<java.lang.ref.WeakReference<ImageView>> list=waiting.get(key);
        if(list!=null){list.add(new java.lang.ref.WeakReference<>(view));return;}
        list=new java.util.ArrayList<>();list.add(new java.lang.ref.WeakReference<>(view));waiting.put(key,list);
        final int epoch=generation, st=style, radius=rounding;
        iconWorker.execute(()->{
            Bitmap result=null;
            try {result=renderIcon(key,name,app.loadIcon(getPackageManager()),st,radius);} catch(RuntimeException ignored){}
            final Bitmap ready=result;
            ui.post(()->{
                if(isDestroyed() || epoch!=generation)return;
                java.util.List<java.lang.ref.WeakReference<ImageView>> targets=waiting.remove(key);
                if(ready==null)return;
                iconCache.put(key,ready);
                if(targets!=null)for(java.lang.ref.WeakReference<ImageView> ref:targets){
                    ImageView v=ref.get();if(v!=null)v.setImageBitmap(ready);
                }
            });
        });
    }
    private void performanceDialog(){
        new android.app.AlertDialog.Builder(this).setTitle("Performance profile")
            .setSingleChoiceItems(GraphicsProfile.NAMES,performance,(d,n)->{
                performance=n;getPreferences(0).edit().putInt("performance313",n).apply();
                if(pendingWarm!=null)ui.removeCallbacks(pendingWarm);
                d.dismiss(); invalidateLayouts(); home();
            }).show();
    }
    private LinearLayout root;
    private FrameLayout stage;
    private boolean verticalDrag, fromDrawer;
    private float reveal;
    private int homePage = 0;
    private static final int HOME_PAGES = 3;
    private boolean buildingPair;
    private void mount(View v) {
        if(stage==null){
            LinearLayout shell=vertical(); shell.setBackgroundColor(Color.BLACK);
            galaxyStatus=new GalaxyStatus(); shell.addView(galaxyStatus,new LinearLayout.LayoutParams(-1,dp(27)));
            stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);
            shell.addView(stage,new LinearLayout.LayoutParams(-1,0,1));setContentView(shell);
        }
        boolean custom=homeVisible || (drawerOpen && !searching);
        galaxyStatus.setVisibility(custom?View.VISIBLE:View.GONE);
        if(custom){
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        android.view.WindowManager.LayoutParams lp=getWindow().getAttributes();
        lp.layoutInDisplayCutoutMode=android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(lp);
    }
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if(v.getParent()!=stage){if(v.getParent()!=null)((android.view.ViewGroup)v.getParent()).removeView(v);stage.addView(v,new FrameLayout.LayoutParams(-1,-1));}
        if(!buildingPair){for(int i=stage.getChildCount()-1;i>=0;i--)if(stage.getChildAt(i)!=v)stage.removeViewAt(i);}
        v.bringToFront();
    }
    private GalaxyStatus galaxyStatus;
    private final class GalaxyStatus extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        GalaxyStatus(){super(LauncherActivity.this);setContentDescription("Status bar");
            setOnClickListener(v->{controls();enterMotion(false);});}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);c.save();float density=getResources().getDisplayMetrics().density;density *= 1.064f; c.scale(density,density);
            float w=getWidth()/density, h=getHeight()/density, y=h/2;
            p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(14);p.setTextAlign(Paint.Align.LEFT);
            String time=android.text.format.DateFormat.getTimeFormat(LauncherActivity.this).format(new java.util.Date());
            c.drawText(time,16,y-(p.ascent()+p.descent())/2,p);
            float left=16+p.measureText(time)+7;
            int level=battery();String percent=level>=0&&level<=100?String.valueOf(level):"?";
            android.os.PowerManager pm=(android.os.PowerManager)getSystemService(POWER_SERVICE);boolean saver=pm!=null&&pm.isPowerSaveMode();
            float right=w-16, bw=saver?34:27;
            c.drawRoundRect(right-bw,y-7,right,y+7,7,7,p);
    if(level>=0 && level<=100){
        c.save();
        Path capsule=new Path();
        capsule.addRoundRect(new RectF(right-bw,y-7,right,y+7),7,7,Path.Direction.CW);
        c.clipPath(capsule);
        p.setColor(0xFF888888);
        c.drawRect(right-bw+bw*level/100f,y-7,right,y+7,p);
        c.restore();
    }
            p.setColor(0xFF222222);p.setTextSize(11);
p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
p.setTextAlign(Paint.Align.CENTER);
            c.drawText(percent,right-bw/2+(saver?5:0),y-(p.ascent()+p.descent())/2,p);
            if(saver){
    float x=right-bw+7;
    p.setColor(0xFF444444);
    p.setStyle(Paint.Style.FILL);

    Path leaf=new Path();
    leaf.moveTo(x-4,y+2);
    leaf.cubicTo(x-5,y-4,x+1,y-4,x+5,y-4);
    leaf.cubicTo(x+6,y+3,x+1,y+4,x-3,y+2);
    leaf.close();
    c.drawPath(leaf,p);
    p.setColor(0xFF444444);
    p.setStrokeWidth(2.0f);
    p.setStrokeCap(Paint.Cap.ROUND);
    c.drawLine(x-6f,y+4f,x-1.5f,y+0.5f,p);

    p.setColor(Color.WHITE);
    p.setStrokeWidth(0.9f);
    p.setStrokeCap(Paint.Cap.ROUND);
    c.drawLine(x-4,y+3,x+1,y-1,p);
}
            right-=bw+6;
            int signal=-1;
            try{android.telephony.TelephonyManager tm=(android.telephony.TelephonyManager)getSystemService(TELEPHONY_SERVICE);android.telephony.SignalStrength ss=tm.getSignalStrength();if(ss!=null)signal=ss.getLevel();}catch(Exception ignored){}
            for(int i=0;i<4;i++){p.setColor(i<signal?Color.WHITE:0xFF555555);float x=right-15+i*4; c.drawRect(x,y+6-(4+i*3),x+2.5f,y+6,p);}
            if(signal<0){p.setColor(Color.WHITE);p.setTextSize(9);c.drawText("?",right-8,y+3,p);}
            right-=23;
            boolean wifi=false;int wifiLevel=-1;
            try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);android.net.NetworkCapabilities nc=cm.getNetworkCapabilities(cm.getActiveNetwork());wifi=nc!=null&&nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);if(wifi){android.net.wifi.WifiManager wm=(android.net.wifi.WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);wifiLevel=android.net.wifi.WifiManager.calculateSignalLevel(wm.getConnectionInfo().getRssi(),4);}}catch(Exception ignored){}
            if(wifi){float x=right-9;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);for(int i=0;i<3;i++){float r=4+i*3;p.setColor(wifiLevel<0||i<=wifiLevel?Color.WHITE:0xFF555555);c.drawArc(x-r,y+6-r,x+r,y+6+r,225,90,false,p);}p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawCircle(x,y+5,1.3f,p);
    p.setTextSize(8);
    p.setTextAlign(Paint.Align.LEFT);
    c.drawText("4",x+8,y-2,p);
    right-=28;}
            java.util.List<android.graphics.drawable.Icon> icons=ByteFixNotifications.icons;
            int count=0;for(android.graphics.drawable.Icon icon:icons){if(count>=4||left+12>right-5)break;try{Drawable d=icon.loadDrawable(LauncherActivity.this);if(d!=null){d=d.mutate();d.setTint(Color.WHITE);d.setBounds((int)left,(int)(y-6),(int)(left+12),(int)(y+6));d.draw(c);left+=15;count++;}}catch(Exception ignored){}}
            if(icons.size()>count&&left+4<right){p.setColor(Color.WHITE);c.drawCircle(left+2,y,1.5f,p);}
            c.restore();postInvalidateDelayed(1500);
        }
    }

    private void resetTransform(View v){if(v!=null){v.setTranslationY(0);v.setAlpha(1);v.setScaleX(1);v.setScaleY(1);if(android.os.Build.VERSION.SDK_INT>=31)v.setRenderEffect(null);}}
    private void beginVertical(){
        fromDrawer=drawerOpen; buildingPair=true;
        home(); drawer(); buildingPair=false;
        savedDrawer.bringToFront();
        drawerOpen=fromDrawer; homeVisible=!fromDrawer;
        verticalDrag=true; if(pendingWarm!=null)ui.removeCallbacks(pendingWarm);
        applyReveal(fromDrawer?1:0);
    }
    private void applyReveal(float p){
        reveal=Math.max(0,Math.min(1,p));
        float h=Math.max(dp(300),stage.getHeight());
        boolean effects=performance!=0;
        boolean fluid=performance==2||performance==4;
        float p2=reveal*reveal*(3-2*reveal);
        float offset=fluid?0f:performance==1?.12f:.45f;
        savedHome.setTranslationY(-h*(fluid?0f:.045f)*reveal);
        savedDrawer.setTranslationY(h*offset*(1-reveal));
        savedHome.setAlpha(effects?1-(fluid?.92f:.35f)*p2:1-reveal);
        savedDrawer.setAlpha(fluid?p2:reveal);
        float depth=performance==4?.09f:performance==2?.065f:.025f;
        float hs=effects?1-depth*p2:1, ds=effects?1-depth+depth*p2:1;
        savedHome.setScaleX(hs);savedHome.setScaleY(hs);
        savedDrawer.setScaleX(ds);savedDrawer.setScaleY(ds);
        if(android.os.Build.VERSION.SDK_INT>=31 && fluid && GraphicsProfile.resolved(this)==4){
            float blur=dp(performance==4?14:8)*Math.round(p2*12)/12f;
            savedHome.setRenderEffect(blur>.5f?android.graphics.RenderEffect.createBlurEffect(blur,blur,android.graphics.Shader.TileMode.CLAMP):null);
        }

    }

    private void endVertical(boolean open){
        verticalDrag=false;settling=true;final float start=reveal,target=open?1:0;
        animateMotion((long)(140+160*Math.abs(target-start)),t->applyReveal(start+(target-start)*t),()->{
            if(open)drawer();else home();
            resetTransform(savedHome);resetTransform(savedDrawer);settling=false;
        });
    }

    private boolean drawerOpen = false;
    private int pageIndex = 0;
    private FrameLayout pageBody; private LinearLayout dots;
    private boolean searching = false;
    private LinearLayout savedHome, savedDrawer;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable pendingSearch, pendingWarm;
    private final android.content.BroadcastReceiver packageChanges = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            invalidateIcons();
            loadApps(); invalidateLayouts();
            if(homeVisible) home(); else if(drawerOpen && !searching) drawer();
        }
    };
    private void invalidateLayouts() {
        stopMotion();
        savedHome=null; savedDrawer=null; pages.evictAll();
        if(pendingWarm!=null) ui.removeCallbacks(pendingWarm);
    }
    private void attach(LinearLayout layout) {
        root=layout;
        if(root.getParent()!=null && root.getParent()!=stage) ((android.view.ViewGroup)root.getParent()).removeView(root);
        mount(root);
    }
    @Override protected void onDestroy() {
        stopMotion(); iconWorker.shutdownNow(); generation++; waiting.clear();
        ui.removeCallbacksAndMessages(null);
        unregisterReceiver(packageChanges);
        super.onDestroy();
    }
    private final java.util.Map<String,String> labels = new java.util.HashMap<>();
    private final android.util.LruCache<String,Drawable> originals = new android.util.LruCache<>(100);
    private final android.util.LruCache<Integer,LinearLayout> pages = new android.util.LruCache<>(3);
    private String appName(ResolveInfo a) {
        String key=keyOf(a), name=labels.get(key);
        if(name==null){name=a.loadLabel(getPackageManager()).toString();labels.put(key,name);}
        return name;
    }

    private final List<ResolveInfo> apps = new ArrayList<>();

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        style = getPreferences(0).getInt("iconStyle31", 5);
        performance = GraphicsProfile.quality(this);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        iconSize = getPreferences(0).getInt("iconSize41", 66);
        rounding = getPreferences(0).getInt("rounding41", 46);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    );
    getWindow().setStatusBarColor(Color.TRANSPARENT);
    getWindow().setBackgroundDrawable(
        new android.graphics.drawable.ColorDrawable(Color.BLACK)
    );

        loadApps();
        android.content.IntentFilter filter=new android.content.IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        if(android.os.Build.VERSION.SDK_INT>=33) registerReceiver(packageChanges,filter,Context.RECEIVER_EXPORTED);
        else registerReceiver(packageChanges,filter);
        home();
        if (!GraphicsProfile.chosen(this)) GraphicsProfile.choose(this, () -> {performance=GraphicsProfile.quality(this); invalidateLayouts(); home();});
        ui.postDelayed(()->{if(!isDestroyed() && homeVisible && !verticalDrag && !settling && performance!=0 && GraphicsProfile.resolved(this)!=1 && savedDrawer==null){buildingPair=true;drawer();buildingPair=false;home();}},650);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        stopMotion(); if(root!=null){root.setTranslationY(0);root.setAlpha(1);}
        home();
    }

    @Override
    protected void onResume() {
        super.onResume();
        int previous=performance;
        performance=GraphicsProfile.quality(this);
        int cache=GraphicsProfile.cache(this);
        iconCache.resize(cache); originals.resize(cache); pages.resize(GraphicsProfile.pageCache(this));
        if(previous!=performance && root!=null){invalidateLayouts();home();}
        if(pendingWarm != null) ui.removeCallbacks(pendingWarm);
        // Package broadcasts refresh the list; ordinary resumes reuse views.
        if(root==null) home();
    }

    @Override protected void onPause(){stopMotion();super.onPause();}

    private int dp(float n) {
        return Math.round(n *
            getResources().getDisplayMetrics().density);
    }

    private GradientDrawable surface(
        int start, int end, int radius
    ) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{start, end}
        );

        d.setCornerRadius(dp(radius));
        if(performance==0){d.setColor(start);}
        else if(performance==3){d.setColors(new int[]{0xFF424242,start,0xFF191919});d.setStroke(dp(1),0xFF555555);}
        else if(performance==2||performance==4){d.setColors(new int[]{performance==4?0xFF526A94:0xFF344866,start,0xFF101827});d.setStroke(dp(1),performance==4?0xFF829CC8:0xFF52698F);}
        else d.setStroke(dp(1),0xFF303030);
        return d;
    }

    private TextView label(
        String value, int size, int color
    ) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams spacing(int bottom) {
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1, -2);

        p.bottomMargin = dp(bottom);
        return p;
    }

    private void base() {
        root = vertical();

        root.setPadding(
            dp(18), dp(14), dp(18), dp(14)
        );

        if (style == 5 && drawerOpen) root.setBackgroundColor(Color.BLACK);
        else root.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{
                0xFF000000,
                0xFF152847,
                0xFF090F20
            }
        ));

        mount(root);
    }

    private void loadApps() {
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(Intent.CATEGORY_LAUNCHER);

        apps.clear();
        labels.clear();
        pages.evictAll();

        apps.addAll(
            getPackageManager().queryIntentActivities(query, 0)
        );

        apps.sort(Comparator.comparing(
            a -> appName(a).toLowerCase(Locale.ROOT)
        ));
    }

    private void launch(ResolveInfo app) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);

            intent.setClassName(
                app.activityInfo.packageName,
                app.activityInfo.name
            );

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);

        } catch (Exception e) {
            Toast.makeText(
                this, "Unable to open application",
                Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void settings() {
        startActivity(new Intent(this, MainActivity.class));
    }

    private int battery() {
        BatteryManager b = (BatteryManager)
            getSystemService(Context.BATTERY_SERVICE);

        return b.getIntProperty(
            BatteryManager.BATTERY_PROPERTY_CAPACITY
        );
    }

    private TextView button(
        String title, Runnable action
    ) {
        TextView t = label(title, 15, TEXT);

        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(17), dp(12), dp(17));
        t.setBackground(surface(CARD, 0xFF242424, 20));

        t.setOnClickListener(v -> action.run());

        return t;
    }

    private float touchX, touchY;
    private boolean homeVisible;
    private int columns = 4;
    private int wallpaper = 0;

    private void home() {
        if(pendingSearch!=null) ui.removeCallbacks(pendingSearch);
        drawerOpen = false; homeVisible = true; searching = false;
        columns = getPreferences(0).getInt("novaColumns",4);
        wallpaper = getPreferences(0).getInt("novaWallpaper",0);
        if(savedHome!=null){if(root!=savedHome || savedHome.getParent()!=stage || !buildingPair) attach(savedHome);return;}
        base(); savedHome=root; root.setPadding(dp(12),dp(10),dp(12),dp(12));
        int[][] colors={{Color.BLACK,Color.BLACK},{0xFF101C38,0xFF05080F},{0xFF302039,0xFF08070C}};
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors[Math.max(0,Math.min(2,wallpaper))]));
        root.setOnLongClickListener(v->{customize();return true;});
        for(int r=0;r<6;r++) {
            LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            root.addView(row,new LinearLayout.LayoutParams(-1,0,1));
            for(int col=0;col<columns;col++) {
                final int slot=homePage*30+r*columns+col;
                String key=getPreferences(0).getString("slot:"+slot,"");
                ResolveInfo app=findApp(key);
                if(app!=null) addNovaTile(row,app,false);
                else {View blank=new View(this);row.addView(blank,new LinearLayout.LayoutParams(0,-1,1));blank.setOnLongClickListener(v->{chooseSlot(slot);return true;});}
            }
        }
        LinearLayout homeDots=new LinearLayout(this);homeDots.setGravity(Gravity.CENTER);
        for(int i=0;i<HOME_PAGES;i++){final int n=i;TextView dot=label(i==homePage?"●":"•",16,i==homePage?TEXT:MUTED);dot.setGravity(Gravity.CENTER);homeDots.addView(dot,new LinearLayout.LayoutParams(dp(24),dp(28)));dot.setOnClickListener(v->switchHome(n));}
        root.addView(homeDots);
        TextView search=label("⌕   Search",16,TEXT);
        search.setGravity(Gravity.CENTER); search.setBackground(surface(0xFF191919,0xFF191919,40));
        LinearLayout.LayoutParams searchParams=new LinearLayout.LayoutParams(-1,dp(42));searchParams.setMargins(dp(16),0,dp(16),dp(8));root.addView(search,searchParams);search.setOnClickListener(v->searchScreen());
        LinearLayout dock=new LinearLayout(this);dock.setGravity(Gravity.CENTER);dock.setPadding(dp(4),dp(4),dp(4),dp(4));
        String[] titles={"Phone","Messages","Browser","Camera"};String[] actions={Intent.ACTION_DIAL,Intent.ACTION_MAIN,Intent.ACTION_VIEW,android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA};
        String[] symbols={"☎","▤","◎","◉"};
        for(int j=0;j<4;j++){final int index=j;Intent intent=new Intent(actions[index]);if(index==1)intent=new Intent(Intent.ACTION_SENDTO,android.net.Uri.parse("smsto:"));if(index==2)intent.setData(android.net.Uri.parse("https://www.google.com"));final Intent launchIntent=intent;
            FrameLayout cell=new FrameLayout(this);cell.setContentDescription(titles[j]);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,dp(56),1);dock.addView(cell,ip);
            ImageView icon=new ImageView(this);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);try{ResolveInfo info=getPackageManager().resolveActivity(launchIntent,0);if(info!=null)icon.setImageDrawable(info.loadIcon(getPackageManager()));else icon.setImageResource(android.R.drawable.ic_menu_view);}catch(Exception e){icon.setImageResource(android.R.drawable.ic_menu_view);}cell.addView(icon,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER));
            cell.setOnClickListener(v->{if(fullEffects()){icon.animate().scaleX(.87f).scaleY(.87f).setDuration(75).withEndAction(()->icon.animate().scaleX(1).scaleY(1).setDuration(130).start()).start();}openIntent(launchIntent);});}
        root.addView(dock,new LinearLayout.LayoutParams(-1,dp(60)));
    }
    private void switchHome(int target){
        if(target<0||target>=HOME_PAGES||target==homePage||settling)return;
        LinearLayout old=savedHome;
        int dir=target>homePage?1:-1;
        homePage=target;savedHome=null;buildingPair=true;home();buildingPair=false;
        final LinearLayout next=savedHome;
        final float w=Math.max(1,stage.getWidth());
        next.setTranslationX(dir*w);settling=true;
        animateMotion(240,t->{old.setTranslationX(-dir*w*t);next.setTranslationX(dir*w*(1-t));},()->{
            old.setTranslationX(0);next.setTranslationX(0);mount(next);settling=false;
        });
    }

    private String keyOf(ResolveInfo a){return a.activityInfo.packageName+"/"+a.activityInfo.name;}
    private ResolveInfo findApp(String key){for(ResolveInfo a:apps)if(keyOf(a).equals(key))return a;return null;}
    private void chooseSlot(int slot){String[] names=new String[apps.size()];for(int i=0;i<apps.size();i++)names[i]=apps.get(i).loadLabel(getPackageManager()).toString();new android.app.AlertDialog.Builder(this).setTitle("Add app").setItems(names,(d,i)->{getPreferences(0).edit().putString("slot:"+slot,keyOf(apps.get(i))).apply();savedHome=null;home();}).setNeutralButton("Home settings",(d,i)->customize()).show();}
    private void placeApp(ResolveInfo app){String[] slots=new String[columns*6];for(int i=0;i<slots.length;i++)slots[i]="Row "+(i/columns+1)+", column "+(i%columns+1);new android.app.AlertDialog.Builder(this).setTitle("Choose home position").setItems(slots,(d,i)->{getPreferences(0).edit().putString("slot:"+(homePage*30+i),keyOf(app)).apply();savedHome=null;home();}).show();}

    private void addNovaTile(LinearLayout row, ResolveInfo app, boolean inDrawer) {
        String name = appName(app);
        String key = app.activityInfo.packageName + "/" + app.activityInfo.name;
        LinearLayout tile = vertical(); tile.setGravity(Gravity.CENTER);
        tile.setPadding(0,dp(2),0,dp(2));
        ImageView icon = new ImageView(this);
        if(style==3) {
            Drawable original=originals.get(key);
            if(original==null){original=app.loadIcon(getPackageManager());originals.put(key,original);}
            Drawable.ConstantState state=original.getConstantState();
            icon.setImageDrawable(state==null?original:state.newDrawable(getResources()));
        } else {
            requestIcon(icon,app,key,name);
        }
        int size = Math.min(iconSize, (int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density-24)/columns-2);
        int edge=dp(Math.max(24,size));
        FrameLayout iconBox=new FrameLayout(this);
        iconBox.addView(icon,new FrameLayout.LayoutParams(edge,edge));
        View badge=new View(this){final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int previous=-1;
            @Override protected void onDraw(Canvas c){int n=ByteFixNotifications.count(app.activityInfo.packageName);if(n>0){paint.setColor(0xFFFF7938);c.drawRoundRect(0,0,getWidth(),getHeight(),dp(9),dp(9),paint);paint.setColor(Color.WHITE);paint.setTextSize(dp(10));paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);c.drawText(n>99?"99+":String.valueOf(n),getWidth()/2f,getHeight()/2f-(paint.ascent()+paint.descent())/2,paint);}if(isShown())postInvalidateDelayed(1500);}
            @Override protected void onAttachedToWindow(){super.onAttachedToWindow();invalidate();}
        };
        iconBox.addView(badge,new FrameLayout.LayoutParams(dp(24),dp(18),Gravity.TOP|Gravity.RIGHT));
        tile.addView(iconBox,new LinearLayout.LayoutParams(edge,edge));
        TextView caption = label(name,11,TEXT); caption.setGravity(Gravity.CENTER); caption.setSingleLine(true); caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tile.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
        tile.setOnTouchListener((v,e)->{if(fullEffects()||performance==1){int a=e.getActionMasked();if(a==android.view.MotionEvent.ACTION_DOWN){v.animate().scaleX(performance==4?.86f:performance==2?.90f:.96f).scaleY(performance==4?.86f:performance==2?.90f:.96f).setDuration(90).start();}else if(a==android.view.MotionEvent.ACTION_UP||a==android.view.MotionEvent.ACTION_CANCEL){v.animate().scaleX(1).scaleY(1).setDuration(130).start();}}return false;});
        tile.setOnClickListener(v -> launch(app));
        tile.setOnLongClickListener(v -> {
            new android.app.AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"Place on home","Remove from home","App information"},(d,i)->{
                if(i==0)placeApp(app);
                else if(i==1){android.content.SharedPreferences.Editor ed=getPreferences(0).edit();for(int j=0;j<HOME_PAGES*30;j++)if(key.equals(getPreferences(0).getString("slot:"+j,"")))ed.remove("slot:"+j);ed.apply();savedHome=null;if(!inDrawer)home();}
                else openIntent(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+app.activityInfo.packageName)));
            }).show();return true;
        });
    }

    private void customize(){
        new android.app.AlertDialog.Builder(this).setTitle("Home settings").setItems(new String[]{"Icon Studio","Wallpaper","Grid size","Settings","Default launcher","Performance profile"},(d,i)->{
            if(i==0) iconStudio();
            if(i==1) new android.app.AlertDialog.Builder(this).setTitle("Wallpaper").setSingleChoiceItems(new String[]{"Pure black","Midnight blue","Nebula"},wallpaper,(a,n)->{getPreferences(0).edit().putInt("novaWallpaper",n).apply();savedHome=null;a.dismiss();home();}).show();
            if(i==2) new android.app.AlertDialog.Builder(this).setTitle("Grid size").setSingleChoiceItems(new String[]{"4 columns","5 columns"},columns-4,(a,n)->{getPreferences(0).edit().putInt("novaColumns",n+4).apply();invalidateLayouts();a.dismiss();home();}).show();
            if(i==3) settings();
            if(i==4) openIntent(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
            if(i==5) performanceDialog();
        }).show();
    }

    private boolean dragging, settling;
    private int direction;
    private LinearLayout currentGrid, nextGrid;
    private long lastDrag;
    private int fps(){return Math.max(1,Math.min(GraphicsProfile.cap(this),Math.min(Math.round(getWindowManager().getDefaultDisplay().getRefreshRate()),performance==2||performance==4?120:performance==1?60:30)));}
    private boolean fullEffects(){return performance==2 || performance==3 || performance==4;}
    private android.view.Choreographer.FrameCallback motion;
    private void stopMotion(){
        if(motion!=null) android.view.Choreographer.getInstance().removeFrameCallback(motion);
        motion=null; settling=false; dragging=false;
        if(verticalDrag || (stage!=null && stage.getChildCount()>1)){
            verticalDrag=false;resetTransform(savedHome);resetTransform(savedDrawer);
            LinearLayout keep=homeVisible?savedHome:(fromDrawer?savedDrawer:savedHome);
            if(keep!=null){root=keep;mount(keep);drawerOpen=keep==savedDrawer;homeVisible=!drawerOpen;searching=false;}
        }
        resetTransform(root);
        if(root!=null)root.setTranslationX(0);
        if(currentGrid!=null){currentGrid.setTranslationX(0);currentGrid.setAlpha(1);}
        if(nextGrid!=null){nextGrid.setTranslationX(0);nextGrid.setAlpha(1);if(nextGrid.getParent()==pageBody)pageBody.removeView(nextGrid);}
        currentGrid=null;nextGrid=null;
    }
    private void animateMotion(long duration, java.util.function.Consumer<Float> update,Runnable end){
        final long adjusted=performance==4?duration*3/2:performance==2?duration*6/5:performance==0?duration*2/3:duration;
        final long[] start={-1},last={-1};
        motion=new android.view.Choreographer.FrameCallback(){public void doFrame(long now){
            if(start[0]<0)start[0]=now;
            float t=Math.min(1f,(now-start[0])/(adjusted*1000000f));
            long tick=(now-start[0]+1000000L)*fps()/1000000000L;
            if(tick>last[0] || t>=1){last[0]=tick;update.accept(1-(1-t)*(1-t)*(1-t));}
            if(t<1)android.view.Choreographer.getInstance().postFrameCallback(this);else{motion=null;end.run();}
        }};android.view.Choreographer.getInstance().postFrameCallback(motion);
    }
    private void enterMotion(boolean up){
        final View v=root;float offset=dp(up?48:-48);v.setTranslationY(offset);v.setAlpha(fullEffects()?.65f:1f);settling=true;
        animateMotion(220,t->{v.setTranslationY(offset*(1-t));if(fullEffects())v.setAlpha(.65f+.35f*t);},()->{v.setTranslationY(0);v.setAlpha(1);settling=false;});
    }
    private void dragPage(float dx){
        int dir=dx<0?1:-1;int target=pageIndex+dir;int total=Math.max(1,(apps.size()+columns*6-1)/(columns*6));
        if(currentGrid==null)currentGrid=(LinearLayout)pageBody.getChildAt(0);
        if(currentGrid==null)return;
        if(direction!=dir && nextGrid!=null){pageBody.removeView(nextGrid);nextGrid.setTranslationX(0);nextGrid.setAlpha(1);nextGrid=null;}
        direction=dir;float w=Math.max(1,pageBody.getWidth());
        if(target<0||target>=total){currentGrid.setTranslationX(dx*.15f);currentGrid.setAlpha(1);return;}
        if(nextGrid==null){nextGrid=pages.get(target);if(nextGrid==null){nextGrid=buildPage(target);pages.put(target,nextGrid);}if(nextGrid.getParent()!=null)((android.view.ViewGroup)nextGrid.getParent()).removeView(nextGrid);pageBody.addView(nextGrid,new FrameLayout.LayoutParams(-1,-1));}
        dx=Math.max(-w,Math.min(w,dx));currentGrid.setTranslationX(dx);nextGrid.setTranslationX(dx+dir*w);
        if(fullEffects()){float f=Math.abs(dx)/w;currentGrid.setAlpha(1-.18f*f);nextGrid.setAlpha(.82f+.18f*f);}
    }
    private void finishDrag(boolean commit){
        if(currentGrid==null){dragging=false;return;}
        final boolean go=commit&&nextGrid!=null;final float w=Math.max(1,pageBody.getWidth()),from=currentGrid.getTranslationX(),to=go?-direction*w:0;
        final int target=pageIndex+direction;settling=true;dragging=false;
        animateMotion(200,t->{float x=from+(to-from)*t;currentGrid.setTranslationX(x);if(nextGrid!=null)nextGrid.setTranslationX(x+direction*w);if(fullEffects()){float f=Math.min(1,Math.abs(x)/w);currentGrid.setAlpha(1-.18f*f);if(nextGrid!=null)nextGrid.setAlpha(.82f+.18f*f);}},()->{stopMotion();if(go)pageIndex=target;renderPage();});
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
        int action=e.getActionMasked();
        if(settling)return true;
        if(action==android.view.MotionEvent.ACTION_DOWN){touchX=e.getX();touchY=e.getY();lastDrag=0;direction=0;}
        float dx=e.getX()-touchX,dy=e.getY()-touchY;
        if(verticalDrag){
            if(action==android.view.MotionEvent.ACTION_MOVE){long now=android.os.SystemClock.uptimeMillis();if(now-lastDrag>=Math.max(1,1000/fps()-2)){lastDrag=now;applyReveal((fromDrawer?1:0)-dy/Math.max(dp(180),stage.getHeight()*.40f));}return true;}
            if(action==android.view.MotionEvent.ACTION_UP || action==android.view.MotionEvent.ACTION_CANCEL){
                if(action==android.view.MotionEvent.ACTION_UP)applyReveal((fromDrawer?1:0)-dy/Math.max(dp(180),stage.getHeight()*.40f));
                endVertical(action==android.view.MotionEvent.ACTION_CANCEL?fromDrawer:(fromDrawer?dy<dp(85):dy<-dp(85)));return true;
            }return true;
        }
        if(action==android.view.MotionEvent.ACTION_MOVE && !dragging && !searching && Math.abs(dy)>dp(14) && Math.abs(dy)>Math.abs(dx)*1.3f && ((homeVisible&&dy<0)||(drawerOpen&&dy>0))){
            android.view.MotionEvent cancel=android.view.MotionEvent.obtain(e);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
            beginVertical();applyReveal((fromDrawer?1:0)-dy/Math.max(dp(180),stage.getHeight()*.40f));return true;
        }
        if(action==android.view.MotionEvent.ACTION_MOVE && drawerOpen&&!searching && (dragging || (Math.abs(dx)>dp(12)&&Math.abs(dx)>Math.abs(dy)*1.3f))){
            if(!dragging){android.view.MotionEvent cancel=android.view.MotionEvent.obtain(e);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();dragging=true;if(pendingWarm!=null)ui.removeCallbacks(pendingWarm);}
            long now=android.os.SystemClock.uptimeMillis();if(now-lastDrag>=Math.max(1,1000/fps()-2)){lastDrag=now;dragPage(dx);}return true;
        }
        if(dragging && (action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL)){if(action==android.view.MotionEvent.ACTION_UP)dragPage(dx);finishDrag(action==android.view.MotionEvent.ACTION_UP&&Math.abs(dx)>dp(65));return true;}
        if(action==android.view.MotionEvent.ACTION_UP && homeVisible && Math.abs(dx)>dp(65) && Math.abs(dx)>Math.abs(dy)*1.3f){
            android.view.MotionEvent cancel=android.view.MotionEvent.obtain(e);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
            switchHome(homePage+(dx<0?1:-1));return true;
        }
        if(action==android.view.MotionEvent.ACTION_UP && ((homeVisible&&Math.abs(dx)<dp(90)&&Math.abs(dy)>dp(85))||(drawerOpen&&!searching&&dy>dp(100)&&Math.abs(dx)<dp(70)))){
            android.view.MotionEvent cancel=android.view.MotionEvent.obtain(e);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
            if(homeVisible&&dy>0){controls();enterMotion(false);}else{beginVertical();endVertical(!fromDrawer);}return true;
        }return super.dispatchTouchEvent(e);
    }

    private void dockItem(
        LinearLayout dock,
        String name,
        Runnable action
    ) {
        LinearLayout t = vertical();
        t.setGravity(Gravity.CENTER);
        ImageView image = new ImageView(this);
        image.setImageBitmap(spaceIcon("dock:" + name, name, null));
        t.addView(image, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView caption = label(name, 10, TEXT);
        caption.setGravity(Gravity.CENTER);
        t.addView(caption);
        t.setPadding(0, dp(4), 0, dp(4));
        t.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(0, -2, 1);

        p.setMargins(dp(4), 0, dp(4), 0);
        dock.addView(t, p);
    }

    private void openIntent(Intent intent) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(
                this, "Application unavailable",
                Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void drawer(){
        drawerOpen=true;homeVisible=false;searching=false;
        if(pendingSearch!=null) ui.removeCallbacks(pendingSearch);
        if(savedDrawer!=null){if(root!=savedDrawer || savedDrawer.getParent()!=stage || !buildingPair) attach(savedDrawer);renderPage();return;}
        base();savedDrawer=root;if(performance==2||performance==4)root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF0B0D13,wallpaper==2?0xFF302039:wallpaper==1?0xFF101C38:0xFF18191E,0xFF050609}));else root.setBackgroundColor(Color.BLACK);root.setPadding(dp(10),dp(16),dp(10),dp(8));
        LinearLayout tabs=new LinearLayout(this);tabs.setGravity(Gravity.CENTER_VERTICAL);TextView appsTab=label("Apps",16,TEXT);appsTab.setGravity(Gravity.CENTER);tabs.addView(appsTab,new LinearLayout.LayoutParams(0,dp(40),1));TextView launcherTab=label("Launchers",16,TEXT);launcherTab.setGravity(Gravity.CENTER);tabs.addView(launcherTab,new LinearLayout.LayoutParams(0,dp(40),1));launcherTab.setOnClickListener(v->startActivity(new Intent(this,MainActivity.class).putExtra("console_page","Launchers")));TextView menu=label("⋮",24,TEXT);menu.setGravity(Gravity.CENTER);tabs.addView(menu,new LinearLayout.LayoutParams(dp(44),dp(40)));menu.setOnClickListener(v->customize());root.addView(tabs,spacing(4));
        pageBody=new FrameLayout(this);root.addView(pageBody,new LinearLayout.LayoutParams(-1,0,1));
        dots=new LinearLayout(this);dots.setGravity(Gravity.CENTER);root.addView(dots,spacing(18));
        LinearLayout search = new LinearLayout(this);
        search.setOrientation(LinearLayout.HORIZONTAL);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setPadding(dp(17),0,dp(17),0);
        search.setBackground(surface(0xFF222222,0xFF222222,40));

        View magnifier = searchSymbol(false);
        search.addView(magnifier,new LinearLayout.LayoutParams(dp(22),dp(22)));

        TextView hint = label("Search",17,0xFFAAAAAA);
        hint.setTypeface(Typeface.create(Typeface.DEFAULT,525,false));
        hint.setTextScaleX(1.02f);
        hint.setTextSize(17.3f);
        hint.setGravity(Gravity.CENTER_VERTICAL);
        hint.setPadding(dp(12),0,0,0);
        search.addView(hint,new LinearLayout.LayoutParams(0,-1,1));

        View mic = searchSymbol(true);
        search.addView(mic,new LinearLayout.LayoutParams(dp(24),dp(24)));

        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1,dp(60));
        sp.setMargins(dp(54),dp(4),dp(54),0);
        root.addView(search,sp);
        search.setOnClickListener(v->searchScreen());
        mic.setOnClickListener(v->voiceSearch());
        renderPage();
    }
    private View searchSymbol(final boolean microphone){
        return new View(this){
            @Override protected void onDraw(Canvas c){
                super.onDraw(c);
                c.save();
                c.scale(getWidth()/24f,getHeight()/24f);
                Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xFFBBBBBB);
                p.setStrokeWidth(1.7f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStyle(Paint.Style.STROKE);

                if(microphone){
                    p.setStyle(Paint.Style.FILL);
                    c.drawRoundRect(9,2,15,14,3,3,p);
                    p.setStyle(Paint.Style.STROKE);
                    c.drawArc(6,5,18,18,0,180,false,p);
                    c.drawLine(9,22,15,22,p);
                    
                    
                    
                }else{
                    c.drawCircle(10,10,7.5f,p);
                    c.drawLine(15.3f,15.3f,21,21,p);
                }
                c.restore();
            }
        };
    }

    private void voiceSearch(){
        try{
            Intent i=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            startActivityForResult(i,941);
        }catch(Exception e){
            Toast.makeText(this,"Voice search unavailable",Toast.LENGTH_SHORT).show();
            searchScreen();
        }
    }

    private LinearLayout buildPage(int index){
        LinearLayout grid=vertical();
        int per=columns*6;
        for(int r=0;r<6;r++){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            grid.addView(row,new LinearLayout.LayoutParams(-1,0,1));
            for(int col=0;col<columns;col++){
                int i=index*per+r*columns+col;
                if(i<apps.size())addNovaTile(row,apps.get(i),true);
                else row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            }
        }
        return grid;
    }
    private void renderPage(){
        int per=columns*6,total=Math.max(1,(apps.size()+per-1)/per);
        pageIndex=Math.max(0,Math.min(total-1,pageIndex));
        LinearLayout grid=pages.get(pageIndex);
        if(grid==null){grid=buildPage(pageIndex);pages.put(pageIndex,grid);}
        if(grid.getParent()!=pageBody){
            pageBody.removeAllViews();
            if(grid.getParent()!=null)((android.view.ViewGroup)grid.getParent()).removeView(grid);
            pageBody.addView(grid,new FrameLayout.LayoutParams(-1,-1));
        }
        if(dots.getChildCount()!=total){
            dots.removeAllViews();
            for(int i=0;i<total;i++){
                final int n=i;TextView dot=label("●",15,MUTED);dot.setGravity(Gravity.CENTER);
                dots.addView(dot,new LinearLayout.LayoutParams(dp(18),dp(24)));
                dot.setOnClickListener(v->{pageIndex=n;renderPage();});
            }
        }
        for(int i=0;i<total;i++)((TextView)dots.getChildAt(i)).setTextColor(i==pageIndex?Color.WHITE:0xFF777777);
        if(pendingWarm!=null) ui.removeCallbacks(pendingWarm);
        final int current=pageIndex;
        pendingWarm=()->{
            if(!drawerOpen || searching || pageIndex!=current || root!=savedDrawer) return;
            int next=current+1<total?current+1:current-1;
            if(next>=0 && pages.get(next)==null) pages.put(next,buildPage(next));
        };
        if(performance!=0 && GraphicsProfile.resolved(this)!=1) ui.postDelayed(pendingWarm,performance==3?1200:performance==1?900:350);
    }
    private LinearLayout card(LinearLayout parent,String title){LinearLayout c=vertical();c.setPadding(dp(16),dp(14),dp(16),dp(14));c.setBackground(surface(0xFF292929,0xFF292929,24));parent.addView(c,spacing(10));TextView t=label(title,17,TEXT);t.setTypeface(null,Typeface.BOLD);c.addView(t,spacing(12));return c;}
    private void searchScreen(){
        drawerOpen=true;homeVisible=false;searching=true;base();root.setBackgroundColor(Color.BLACK);root.setPadding(dp(10),dp(12),dp(10),dp(8));
        ScrollView scroll=new ScrollView(this);LinearLayout results=vertical();scroll.addView(results);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBackground(surface(0xFF383838,0xFF383838,40));
        EditText input=new EditText(this);input.setSingleLine(true);input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setHint("Search");input.setBackgroundColor(Color.TRANSPARENT);input.setPadding(dp(20),0,0,0);bar.addView(input,new LinearLayout.LayoutParams(0,dp(52),1));TextView clear=label("×",26,TEXT);clear.setGravity(Gravity.CENTER);bar.addView(clear,new LinearLayout.LayoutParams(dp(48),dp(52)));clear.setOnClickListener(v->input.setText(""));root.addView(bar);
        renderSearch(results,"");input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int st,int b,int c){if(pendingSearch!=null) ui.removeCallbacks(pendingSearch);
            final String q=s.toString();
            pendingSearch=()->{if(searching && results.isAttachedToWindow()) renderSearch(results,q);};
            ui.postDelayed(pendingSearch,performance==0?220:performance==1?160:100);}});input.requestFocus();input.postDelayed(()->((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT),150);
    }
    private void renderSearch(LinearLayout results,String query){results.removeAllViews();LinearLayout c=card(results,query.isEmpty()?"Suggested apps":"Searched apps");LinearLayout row=null;int count=0;for(ResolveInfo a:apps){if(!appName(a).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))continue;if(query.isEmpty()&&count>=8)break;if(count%columns==0){row=new LinearLayout(this);c.addView(row);}addNovaTile(row,a,true);count++;}if(count==0)c.addView(label("No matching apps",15,MUTED));else if(count%columns!=0)for(int i=count%columns;i<columns;i++)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));LinearLayout topics=card(results,"Settings");String[] names={"Wi-Fi","Bluetooth","Display","Battery","Apps"};String[] actions={android.provider.Settings.ACTION_WIFI_SETTINGS,android.provider.Settings.ACTION_BLUETOOTH_SETTINGS,android.provider.Settings.ACTION_DISPLAY_SETTINGS,android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS,android.provider.Settings.ACTION_APPLICATION_SETTINGS};for(int i=0;i<names.length;i++){final String action=actions[i];if(query.isEmpty()||names[i].toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))topics.addView(button(names[i],()->openIntent(new Intent(action))),spacing(4));}}
    private void quickTile(LinearLayout row,String title,Runnable action){
        TextView t=label(title,15,TEXT);t.setGravity(Gravity.CENTER);t.setBackground(surface(0xFF303030,0xFF303030,26));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(64),1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(t,lp);t.setOnClickListener(v->action.run());
    }
    private void controls(){
        homeVisible=false;drawerOpen=false;searching=false;base();root.setBackgroundColor(0xFF101010);
        TextClock clock=new TextClock(this);clock.setFormat12Hour("h:mm");clock.setFormat24Hour("HH:mm");clock.setTextColor(TEXT);clock.setTextSize(38);root.addView(clock);
        TextClock date=new TextClock(this);date.setFormat12Hour("EEE, MMM d");date.setFormat24Hour("EEE, MMM d");date.setTextColor(MUTED);root.addView(date,spacing(12));
        ScrollView scroll=new ScrollView(this);LinearLayout panel=vertical();scroll.addView(panel);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=new LinearLayout(this);panel.addView(row);quickTile(row,"Wi-Fi",()->openIntent(new Intent(android.provider.Settings.Panel.ACTION_WIFI)));quickTile(row,"Bluetooth",()->openIntent(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)));
        LinearLayout row2=new LinearLayout(this);panel.addView(row2);quickTile(row2,"Mobile data",()->openIntent(new Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY)));quickTile(row2,"Airplane",()->openIntent(new Intent(android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS)));
        LinearLayout row3=new LinearLayout(this);panel.addView(row3);quickTile(row3,"Do not disturb",()->openIntent(new Intent("android.settings.ZEN_MODE_SETTINGS")));quickTile(row3,"Power saver",()->openIntent(new Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        android.media.AudioManager audio=(android.media.AudioManager)getSystemService(AUDIO_SERVICE);LinearLayout sliders=card(panel,"Volume and brightness");SeekBar volume=new SeekBar(this);volume.setMax(audio.getStreamMaxVolume(3));volume.setProgress(audio.getStreamVolume(3));sliders.addView(volume);volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int p,boolean u){if(u)try{audio.setStreamVolume(3,p,0);}catch(Exception ignored){}}});SeekBar bright=new SeekBar(this);bright.setMax(100);float current=getWindow().getAttributes().screenBrightness;bright.setProgress(current<0?50:Math.round(current*100));sliders.addView(bright);bright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int p,boolean u){if(u){android.view.WindowManager.LayoutParams w=getWindow().getAttributes();w.screenBrightness=Math.max(.05f,p/100f);getWindow().setAttributes(w);}}});sliders.addView(label("Brightness applies to launcher only",12,MUTED));
        panel.addView(label("Notifications",23,TEXT),spacing(8));
        LinearLayout cards=vertical();panel.addView(cards);renderNotificationCards(cards);
        panel.addView(button("Notification access",()->openIntent(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))),spacing(8));
        root.addView(button("Return home",()->home()));
        final LinearLayout screen=root;
        ui.postDelayed(new Runnable(){public void run(){if(root!=screen||!screen.isAttachedToWindow())return;renderNotificationCards(cards);ui.postDelayed(this,2000);}},2000);
    }
    private Object lastNotificationSnapshot;
    private LinearLayout lastNotificationContainer;
    private void renderNotificationCards(LinearLayout cards){
        java.util.List<android.service.notification.StatusBarNotification> list=ByteFixNotifications.entries;
        if(lastNotificationContainer==cards&&lastNotificationSnapshot==list)return;
        lastNotificationContainer=cards;lastNotificationSnapshot=list;cards.removeAllViews();
        if(list.isEmpty()){cards.addView(label(ByteFixNotifications.active==null?"Enable notification access below":"No notifications",14,MUTED),spacing(12));return;}
        for(android.service.notification.StatusBarNotification n:list){
            android.app.Notification note=n.getNotification();android.os.Bundle extras=note.extras;
            String app=n.getPackageName();try{app=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(app,0)).toString();}catch(Exception ignored){}
            LinearLayout box=vertical();box.setPadding(dp(14),dp(12),dp(14),dp(12));box.setBackground(surface(0xFF262626,0xFF262626,22));cards.addView(box,spacing(8));
            box.addView(label(app,12,MUTED));
            CharSequence title=extras.getCharSequence(android.app.Notification.EXTRA_TITLE);CharSequence body=extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT);if(body==null)body=extras.getCharSequence(android.app.Notification.EXTRA_TEXT);
            if(title!=null)box.addView(label(title.toString(),16,TEXT));
            TextView detail=label(body==null?"":body.toString(),14,TEXT);detail.setMaxLines(2);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);box.addView(detail);
            LinearLayout actions=new LinearLayout(this);box.addView(actions);quickTile(actions,"Expand",()->detail.setMaxLines(detail.getMaxLines()==2?30:2));
            if(note.contentIntent!=null)quickTile(actions,"Open",()->{try{note.contentIntent.send();}catch(Exception ignored){}});
            if(n.isClearable())quickTile(actions,"Clear",()->{if(ByteFixNotifications.active!=null)ByteFixNotifications.active.cancelNotification(n.getKey());});
        }
        cards.addView(button("Clear all dismissible",()->{if(ByteFixNotifications.active!=null)for(android.service.notification.StatusBarNotification n:list)if(n.isClearable())ByteFixNotifications.active.cancelNotification(n.getKey());}));
    }

    private void iconStudio() {
        searching = false;
        drawerOpen = false;
        homeVisible = false;
        base();
        root.addView(button("‹ Return home", () -> home()), spacing(12));
        root.addView(label("Icon Studio", 30, TEXT), spacing(12));
        String[] styles = {"Space Glass", "Space Neon", "Space Minimal", "Original", "Galaxy UI", "Obsidian"};
        for (int i = 0; i < styles.length; i++) {
            final int selected = i;
            root.addView(button((style == i ? "✓  " : "") + styles[i], () -> {
                style = selected; saveIcons(); iconStudio();
            }), spacing(6));
        }
        iconSlider("Icon size", 36, 100, iconSize, true);
        iconSlider("Corner rounding", 8, 48, rounding, false);
    }

    private void iconSlider(String title, int min, int max, int value, boolean size) {
        TextView caption = label(title + "  •  " + value, 14, TEXT);
        root.addView(caption);
        SeekBar slider = new SeekBar(this);
        slider.setMax(max-min); slider.setProgress(value-min);
        root.addView(slider);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { saveIcons(); }
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (size) iconSize = p+min; else rounding = p+min;
                caption.setText(title + "  •  " + (p+min));
            }
        });
    }

    private void saveIcons() {
        getPreferences(0).edit().putInt("iconStyle31", style).putInt("iconSize41", iconSize).putInt("rounding41", rounding).apply();
        invalidateIcons();
        invalidateLayouts();
    }

    private void obsidianIcon(Canvas c, Paint p, String key, String name, Drawable original, int rounding) {
        RectF box = new RectF(4,4,124,124);
        float r = rounding;
        p.setShader(new LinearGradient(0,4,0,124,new int[]{0xFF383838,0xFF222222,0xFF101010},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(box,r,r,p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(0xFF303030);
        c.drawRoundRect(box,r,r,p); p.setStyle(Paint.Style.FILL);
        Bitmap art = Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
        Canvas a = new Canvas(art);
        if (original instanceof android.graphics.drawable.AdaptiveIconDrawable) {
            Drawable fg = ((android.graphics.drawable.AdaptiveIconDrawable)original).getForeground();
            if (fg != null) { original.setBounds(18,18,110,110); original.draw(a); }
            else { original.setBounds(20,20,108,108); original.draw(a); }
        } else if (original != null) {
            original.setBounds(20,20,108,108); original.draw(a);
        } else {
            Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(Color.WHITE);
            if (name.equals("apps")) {
                for(int x=0;x<3;x++) for(int y=0;y<3;y++) a.drawRoundRect(new RectF(30+x*25,30+y*25,48+x*25,48+y*25),5,5,q);
            } else {
                q.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); q.setTextSize(76); q.setTextAlign(Paint.Align.CENTER);
                a.drawText(name.equals("phone") ? "☎" : "⚙",64,64-(q.ascent()+q.descent())/2,q);
            }
        }
        ColorMatrix gray = new ColorMatrix(); gray.setSaturation(0);
        gray.postConcat(new ColorMatrix(new float[]{.75f,0,0,0,35,0,.75f,0,0,35,0,0,.75f,0,35,0,0,0,1,0}));
        p.setColorFilter(new ColorMatrixColorFilter(gray));
        Path mask = new Path(); mask.addRoundRect(box,r,r,Path.Direction.CW);
        c.save(); c.clipPath(mask); c.drawBitmap(art,0,0,p); p.setColorFilter(null);
        p.setShader(new LinearGradient(0,4,0,124,0x15FFFFFF,0x38000000,Shader.TileMode.CLAMP));
        c.drawRoundRect(box,r,r,p); p.setShader(null); c.restore();
        art.recycle();
    }

    private void galaxyIcon(Canvas c, Paint p, String key, String name, Drawable original, int rounding) {
        String pkg = key.split("/", 2)[0];
        boolean google = pkg.startsWith("com.google.") || pkg.equals("com.android.vending") || pkg.equals("com.android.chrome");
        int bg = 0xFFF8FAFF;
        String symbol = "";
        if (pkg.equals("com.android.vending")) symbol = "store";
        else if (pkg.equals("com.google.android.gm")) symbol = "gmail";
        else if (pkg.equals("com.google.android.apps.maps")) symbol = "maps";
        else if (pkg.equals("com.google.android.apps.docs")) symbol = "drive";
        else if (pkg.equals("com.google.android.youtube")) symbol = "youtube";
        else if (name.equals("phone") || name.equals("dialer")) {bg=0xFF24C76B; symbol="☎";}
        else if (name.contains("settings")) {bg=0xFF8794A6; symbol="⚙";}
        else if (name.contains("camera")) {bg=0xFFEF5368; symbol="camera";}
        else if (name.contains("message") && !google) {bg=0xFF368AFF; symbol="message";}
        else if (name.equals("apps") && original==null) {bg=0xFF497EF4; symbol="grid";}
        RectF box = new RectF(4,4,124,124);
        float radius = Math.max(24, rounding);
        p.setColor(bg); c.drawRoundRect(box,radius,radius,p);
        p.setColor(Color.WHITE);
        if (symbol.equals("store")) {
            triangle(c,p,0xFF4285F4,37,25,37,103,76,64);
            triangle(c,p,0xFF34A853,37,25,76,64,87,51);
            triangle(c,p,0xFFEA4335,37,103,76,64,87,77);
            triangle(c,p,0xFFFBBC04,76,64,87,51,108,64);
            triangle(c,p,0xFFFBBC04,76,64,108,64,87,77);
        } else if (symbol.equals("gmail")) {
            p.setStrokeWidth(12); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF4285F4); c.drawLine(29,40,29,91,p);
            p.setColor(0xFF34A853); c.drawLine(99,40,99,91,p);
            p.setColor(0xFFEA4335); c.drawLine(29,40,64,67,p); c.drawLine(64,67,99,40,p);
        } else if (symbol.equals("drive")) {
            triangle(c,p,0xFF34A853,49,26,19,80,37,99);
            triangle(c,p,0xFFFBBC04,49,26,72,26,105,80);
            triangle(c,p,0xFF4285F4,37,99,105,99,105,80);
            triangle(c,p,0xFF4285F4,37,99,48,80,105,80);
        } else if (symbol.equals("maps")) {
            p.setColor(0xFF4285F4); c.drawCircle(64,51,29,p);
            triangle(c,p,0xFF34A853,38,62,90,62,64,108);
            p.setColor(Color.WHITE); c.drawCircle(64,51,11,p);
        } else if (symbol.equals("youtube")) {
            p.setColor(0xFFFF0033); c.drawRoundRect(new RectF(20,36,108,92),17,17,p);
            triangle(c,p,Color.WHITE,54,49,54,79,80,64);
        } else if (symbol.equals("camera")) {
            c.drawRoundRect(new RectF(24,38,104,94),12,12,p); p.setColor(bg); c.drawCircle(64,66,20,p); p.setColor(Color.WHITE); c.drawCircle(64,66,12,p);
        } else if (symbol.equals("message")) {
            c.drawRoundRect(new RectF(24,30,104,87),20,20,p); triangle(c,p,Color.WHITE,39,78,39,101,65,82);
        } else if (symbol.equals("grid")) {
            for(int x=0;x<3;x++) for(int y=0;y<3;y++) c.drawCircle(38+x*26,38+y*26,7,p);
        } else if (!symbol.isEmpty()) {
            p.setColor(Color.WHITE); p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); p.setTextSize(65); p.setTextAlign(Paint.Align.CENTER); c.drawText(symbol,64,64-(p.ascent()+p.descent())/2,p);
        } else if (original != null) {
            // Preserve recognizable app artwork, but normalize the outer mask.
            Path mask = new Path(); mask.addRoundRect(box,radius,radius,Path.Direction.CW);
            c.save(); c.clipPath(mask);
            if (original instanceof android.graphics.drawable.AdaptiveIconDrawable) {
                Drawable fg = ((android.graphics.drawable.AdaptiveIconDrawable)original).getForeground();
                Drawable back = ((android.graphics.drawable.AdaptiveIconDrawable)original).getBackground();
                if (!google && back != null) {back.setBounds(-18,-18,146,146); back.draw(c);}
                if (fg != null) {fg.setBounds(-12,-12,140,140); fg.draw(c);}
            } else {original.setBounds(20,20,108,108); original.draw(c);}
            c.restore();
        }
    }

    private void triangle(Canvas c, Paint p, int color, float x1,float y1,float x2,float y2,float x3,float y3) {
        p.setColor(color); Path path = new Path(); path.moveTo(x1,y1); path.lineTo(x2,y2); path.lineTo(x3,y3); path.close(); c.drawPath(path,p);
    }

    private Bitmap spaceIcon(String key, String name, Drawable original) {
        Bitmap cached = iconCache.get(key);
        if (cached != null) return cached;
        Bitmap b=renderIcon(key,name,original,style,rounding); iconCache.put(key,b); return b;
    }
    private Bitmap renderIcon(String key,String name,Drawable original,int style,int rounding) {
        Bitmap b = Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        String n = name.toLowerCase(Locale.ROOT);
        if (style == 5) { obsidianIcon(c,p,key,n,original,rounding); return b; }
        if (style == 4) { galaxyIcon(c, p, key, n, original,rounding); return b; }
        String k = key.toLowerCase(Locale.ROOT);
        int color = 0xFF548CFF;
        String glyph = "";
        if (k.startsWith("com.android.vending/") || n.equals("play store")) { color=0xFF24D8A0; glyph="playstore"; }
        else if (n.equals("phone") || n.equals("dialer")) {color=0xFF28D997; glyph="☎";}
        else if (n.contains("message")) {color=0xFF38A9FF; glyph="message";}
        else if (n.contains("camera")) {color=0xFF7796BB; glyph="camera";}
        else if (n.contains("settings")) {color=0xFF819FC9; glyph="⚙";}
        else if (n.equals("youtube")) {color=0xFFFF405D; glyph="play";}
        else if (n.contains("gallery") || n.equals("photos")) {color=0xFFB079FF; glyph="gallery";}
        else if (n.contains("calculator")) {glyph="±";}
        else if (n.equals("files") || n.contains("file manager")) {color=0xFFFFB84D; glyph="folder";}
        else if (n.equals("chrome")) {color=0xFF49B9FF; glyph="chrome";}
        else if (n.equals("apps") && original == null) {glyph="grid";}
        RectF box = new RectF(4,4,124,124);
        float r = rounding;
        if (style == 0 || style == 3) p.setShader(new LinearGradient(0,0,128,128,color,0xFF101C35,Shader.TileMode.CLAMP));
        else p.setColor(0xFF101827);
        c.drawRoundRect(box,r,r,p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(style==1?4:2); p.setColor(style==1?color:0x88FFFFFF);
        c.drawRoundRect(box,r,r,p); p.setStyle(Paint.Style.FILL);
        p.setColor(style==1?color:Color.WHITE);
        if (glyph.equals("playstore") || glyph.equals("play")) {
            Path path=new Path(); path.moveTo(43,30); path.lineTo(101,64); path.lineTo(43,98); path.close();
            if(glyph.equals("playstore") && style==0) p.setShader(new LinearGradient(43,30,95,98,new int[]{0xFF59E6FF,0xFF63FF9C,0xFFFFD45A,0xFFFF7184},null,Shader.TileMode.CLAMP));
            c.drawPath(path,p); p.setShader(null);
        } else if(glyph.equals("camera")) {
            c.drawRoundRect(new RectF(25,38,103,92),12,12,p); p.setColor(0xFF292929); c.drawCircle(64,65,21,p); p.setColor(color); c.drawCircle(64,65,12,p);
        } else if(glyph.equals("message")) {
            c.drawRoundRect(new RectF(25,30,103,85),18,18,p); Path tail=new Path(); tail.moveTo(39,75);tail.lineTo(39,101);tail.lineTo(65,78);tail.close();c.drawPath(tail,p);
        } else if(glyph.equals("folder")) {
            c.drawRoundRect(new RectF(24,42,104,96),9,9,p);c.drawRoundRect(new RectF(24,32,65,55),8,8,p);
        } else if(glyph.equals("grid")) {
            for(int x=0;x<3;x++) for(int y=0;y<3;y++) c.drawRoundRect(new RectF(30+x*25,30+y*25,48+x*25,48+y*25),5,5,p);
        } else if(glyph.equals("gallery")) {
            c.drawRoundRect(new RectF(24,25,104,103),12,12,p);p.setColor(color);c.drawCircle(78,46,9,p);Path m=new Path();m.moveTo(29,94);m.lineTo(54,57);m.lineTo(78,85);m.lineTo(91,69);m.lineTo(100,94);m.close();c.drawPath(m,p);
        } else if(glyph.equals("chrome")) {
            c.drawCircle(64,64,38,p);p.setColor(color);c.drawCircle(64,64,30,p);p.setColor(Color.WHITE);c.drawCircle(64,64,19,p);p.setColor(0xFF2369BC);c.drawCircle(64,64,15,p);
        } else if(!glyph.isEmpty()) {
            p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(66);p.setTextAlign(Paint.Align.CENTER);c.drawText(glyph,64,64-(p.ascent()+p.descent())/2,p);
        } else if(original!=null) {
            original.setBounds(25,25,103,103);
            if(style==2) original.setColorFilter(new ColorMatrixColorFilter(new float[]{0,0,0,0,240,0,0,0,0,245,0,0,0,0,255,0,0,0,1,0}));
            original.draw(c); original.clearColorFilter();
        }
        return b;
    }

    @Override
    public void onBackPressed() {
        stopMotion(); if(root!=null){root.setTranslationY(0);root.setAlpha(1);}
        if(searching){searching=false;drawer();}else home();
    }
}
