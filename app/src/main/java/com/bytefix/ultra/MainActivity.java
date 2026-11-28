package com.bytefix.ultra;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Build;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;

import java.util.ArrayList;
import java.util.Locale;
import java.util.ArrayDeque;

public class MainActivity extends Activity {

    private static final String VERSION = "5.12.1 BETA";
    private static final String BUILD_NUMBER = "066";

    private LinearLayout layout;
    private String currentPage = "Settings";
    private boolean reverseMotion;

    private boolean spaceMode;
    private String spaceQuality;
    private boolean darkMode;
    private boolean animations;
    private boolean compactMode;
    private boolean showDeviceCard;

    private int BG;
    private int CARD;
    private int TEXT;
    private int SECONDARY;
    private int ACCENT;

    private final ArrayList<View> cards = new ArrayList<>();
    private final ArrayList<String> keywords = new ArrayList<>();
    private final ArrayDeque<String> history = new ArrayDeque<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        spaceMode = getPreferences(0).getBoolean("spaceMode", false);
        spaceQuality = getPreferences(0).getString("spaceQuality", "Balanced");
        darkMode = getPreferences(0)
            .getBoolean("darkMode", false);

        animations = getPreferences(0)
            .getBoolean("animations", true);

        compactMode = getPreferences(0)
            .getBoolean("compactMode", false);

        showDeviceCard = getPreferences(0)
            .getBoolean("showDeviceCard", true);

        ACCENT = getPreferences(0)
            .getInt("accent", Color.parseColor("#3978FF"));

        home();
        if (!GraphicsProfile.chosen(this)) GraphicsProfile.choose(this, this::home);
        String consolePage = getIntent().getStringExtra("console_page");
        if ("Launchers".equals(consolePage) || "Connections".equals(consolePage) || "Display".equals(consolePage) ||
            "Sounds and vibration".equals(consolePage) || "Storage".equals(consolePage) ||
            "About phone".equals(consolePage) || "Launcher performance".equals(consolePage)) navigate(consolePage);
    }

    // ==========================================
    // BYTEFIX THEME ENGINE
    // ==========================================

    private void selectSpace(boolean enabled) {
        spaceMode = enabled;
        getPreferences(0).edit().putBoolean("spaceMode", enabled).apply();
        home();
    }

    private void spaceDock(LinearLayout dock, String label, Runnable action) {
        TextView item = text(label, 13, TEXT);
        item.setGravity(Gravity.CENTER);
        item.setBackground(ripple());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
        p.setMargins(dp(3),0,dp(3),0);
        dock.addView(item,p);
        item.setOnClickListener(v -> action.run());
    }

    private void spaceDashboard() {
        LinearLayout hero = panel();
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF365B83,0xFF283052,0xFF121A2C});
        surface.setCornerRadius(dp(28));
        if (!spaceQuality.equals("Eco")) hero.setBackground(surface);
        hero.addView(badge("SPACE / EVOLUTION", 0xFF405B85));
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm a"); clock.setFormat24Hour("HH:mm");
        clock.setTextSize(40); clock.setTextColor(TEXT);
        clock.setPadding(0,dp(14),0,dp(4));
        hero.addView(clock);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, MMM d"); date.setFormat24Hour("EEEE, MMM d");
        date.setTextColor(SECONDARY); date.setTextSize(14); hero.addView(date);
        hero.addView(text("\n" + Build.MODEL + "  •  Android " + Build.VERSION.RELEASE, 15, TEXT));
        int level = batteryLevel();
        hero.addView(text(level >= 0 && level <= 100 ? "Battery  " + level + "%" : "Battery unavailable", 16, TEXT));
        ProgressBar bar = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgress(Math.max(0,Math.min(100,level)));
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT)); hero.addView(bar);
        hero.addView(text("\n" + spaceQuality + " rendering  •  Tap for device details", 12, SECONDARY));
        hero.setOnClickListener(v -> navigate("ByteFix Device Center"));
        layout.addView(hero,spacing(14));
        
    }

    private void spaceTiles() {
        section("MISSION CONTROL");
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        spaceTile(grid, "◈", "Observatory", "Device metrics", "Space Observatory");
        spaceTile(grid, "⚡", "Controls", "Audio & display", "Space Control Center");
        layout.addView(grid, spacing(8));
        LinearLayout second = new LinearLayout(this);
        spaceTile(second, "✦", "Studio", "Personalize", "Space Studio");
        spaceTile(second, "⌁", "Network", "Connectivity", "Network information");
        layout.addView(second, spacing(12));
        spaceMeters();
    }

    private void spaceTile(LinearLayout parent, String icon, String title, String detail, String destination) {
        LinearLayout tile = panel();
        tile.setBackground(ripple());
        TextView glyph = text(icon, 30, 0xFFB9D8FF);
        tile.addView(glyph);
        TextView heading = text(title, 16, TEXT);
        heading.setTypeface(null, Typeface.BOLD);
        tile.addView(heading);
        tile.addView(text(detail, 12, SECONDARY));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.setMargins(dp(3),0,dp(3),0);
        parent.addView(tile,p);
        tile.setOnClickListener(v -> navigate(destination));
    }

    private void spaceMeters() {
        ActivityManager am = (ActivityManager)getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(m);
        StatFs disk = new StatFs(Environment.getDataDirectory().getPath());
        LinearLayout metrics = panel();
        metrics.addView(text("DEVICE SNAPSHOT", 11, SECONDARY));
        meter(metrics, "Memory used", m.totalMem > 0 ? (int)(100.0*(m.totalMem-m.availMem)/m.totalMem) : -1);
        meter(metrics, "Storage used", disk.getTotalBytes()>0 ? (int)(100.0*(disk.getTotalBytes()-disk.getAvailableBytes())/disk.getTotalBytes()) : -1);
        meter(metrics, "Battery", batteryLevel());
        layout.addView(metrics, spacing(14));
    }

    private void meter(LinearLayout parent, String label, int value) {
        TextView caption = text(label + "  •  " + (value>=0 && value<=100 ? value+"%" : "Unavailable"), 13, TEXT);
        caption.setPadding(0,dp(12),0,dp(4));
        parent.addView(caption);
        ProgressBar bar = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgress(Math.max(0,Math.min(100,value)));
        bar.setProgressTintList(ColorStateList.valueOf(0xFF8DBBFF));
        parent.addView(bar,new LinearLayout.LayoutParams(-1,dp(8)));
    }

    private void applyTheme() {

        BG = Color.parseColor(
            darkMode ? "#0D1016" : "#F1F4F9"
        );

        CARD = Color.parseColor(
            darkMode ? "#1B202A" : "#FFFFFF"
        );

        TEXT = Color.parseColor(
            darkMode ? "#F5F7FF" : "#161B25"
        );

        SECONDARY = Color.parseColor(
            darkMode ? "#A5ADBD" : "#70798B"
        );

        if (spaceMode) {
            BG = 0xFF080F20; CARD = 0xFF18263D;
            TEXT = 0xFFF4F8FF; SECONDARY = 0xFFB4C5DD;
        }
        
getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
getWindow().setStatusBarColor(Color.TRANSPARENT);

android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
lp.layoutInDisplayCutoutMode =
    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
getWindow().setAttributes(lp);

        getWindow().setNavigationBarColor(BG);

        getWindow().getDecorView().setSystemUiVisibility(
            (darkMode || spaceMode) ? 0 :
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );
    }

    // ==========================================
    // PAGE ENGINE
    // ==========================================

    private final class SettingsStatus extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        SettingsStatus(){super(MainActivity.this);setContentDescription("Status bar");
            }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);c.save();float density=getResources().getDisplayMetrics().density;density *= 1.064f; c.scale(density,density);
            float w=getWidth()/density, h=getHeight()/density, y=h/2;
            p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(14);p.setTextAlign(Paint.Align.LEFT);
            String time=android.text.format.DateFormat.getTimeFormat(MainActivity.this).format(new java.util.Date());
            c.drawText(time,16,y-(p.ascent()+p.descent())/2,p);
            float left=16+p.measureText(time)+7;
            BatteryManager manager = getSystemService(BatteryManager.class);
            int level = manager == null ? -1 :
                manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);String percent=level>=0&&level<=100?String.valueOf(level):"?";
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
            int count=0;for(android.graphics.drawable.Icon icon:icons){if(count>=4||left+12>right-5)break;try{Drawable d=icon.loadDrawable(MainActivity.this);if(d!=null){d=d.mutate();d.setTint(Color.WHITE);d.setBounds((int)left,(int)(y-6),(int)(left+12),(int)(y+6));d.draw(c);left+=15;count++;}}catch(Exception ignored){}}
            if(icons.size()>count&&left+4<right){p.setColor(Color.WHITE);c.drawCircle(left+2,y,1.5f,p);}
            c.restore();postInvalidateDelayed(1500);
        }
    }


    private void page(String name) {

        applyTheme();
        currentPage = name;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        if (spaceMode && !spaceQuality.equals("Eco")) scroll.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[]{0xFF080F20,0xFF222C48,0xFF101827}));
        else if (GraphicsProfile.quality(this)==2 || GraphicsProfile.quality(this)==4) {
            scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                darkMode ? new int[]{0xFF080D19,0xFF202D48,0xFF101622} : new int[]{0xFFEAF2FF,0xFFF8FAFF,0xFFDCE7F8}));
        } else scroll.setBackgroundColor(BG);

        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(18), dp(12), dp(18), dp(32));
        layout.setClipChildren(false); layout.setClipToPadding(false);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        if (!name.equals("Settings")) {

            TextView back = text("‹", 34, ACCENT);
            back.setGravity(Gravity.CENTER);
            back.setBackground(ripple());

            top.addView(back, new LinearLayout.LayoutParams(
                dp(46), dp(46)
            ));

            back.setOnClickListener(v -> goBack());
        }

        TextView logo = text(spaceMode ? "  SPACE / 02" : "  BYTEFIX", 15, TEXT);
        logo.setTypeface(null, Typeface.BOLD);
        logo.setLetterSpacing(0.12f);

        top.addView(logo, new LinearLayout.LayoutParams(
            0, -2, 1
        ));

        top.addView(badge("5.12.1", 0xFF405B85));
        layout.addView(top);

        TextView title = text(name.equals("Root") ? "Root — Demo" : name, 38, TEXT);
        title.setTypeface(null, Typeface.BOLD);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setLetterSpacing(-.035f);
        title.setPadding(dp(4), dp(24), 0, dp(6));

        layout.addView(title);

        TextView subtitle = text(
            (spaceMode ? "Space UI 2  •  " : "ByteFix OS Experience  •  ") + VERSION,
            12, SECONDARY
        );

        subtitle.setPadding(dp(4), 0, 0, dp(20));
        layout.addView(subtitle);

        scroll.addView(layout);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG);
        SettingsStatus statusBar = new SettingsStatus();
        statusBar.setBackgroundColor(Color.BLACK);
        container.addView(statusBar,new LinearLayout.LayoutParams(-1,dp(27)));
        if (spaceMode) {
            LinearLayout shell = new LinearLayout(this);
            shell.setOrientation(LinearLayout.VERTICAL);
            shell.setBackgroundColor(BG);
            shell.addView(scroll, new LinearLayout.LayoutParams(-1,0,1));
            LinearLayout dock = new LinearLayout(this);
            dock.setPadding(dp(8),dp(6),dp(8),dp(6));
            dock.setBackgroundColor(0xFF101B30);
            spaceDock(dock,"Home", () -> home());
            spaceDock(dock,"Device", () -> navigate("Space Observatory"));
            spaceDock(dock,"Controls", () -> navigate("Space Control Center"));
            spaceDock(dock,"Launchers", () -> navigate("Launchers"));
            spaceDock(dock,"UI", () -> navigate("Interface selection"));
            shell.addView(dock);
            container.addView(shell,new LinearLayout.LayoutParams(-1,0,1));
        } else container.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(container);

        layout.setFocusableInTouchMode(true);
        layout.requestFocus();

        final boolean backwards = reverseMotion;
        reverseMotion = false;
        final LinearLayout incoming = layout;
        final int q = GraphicsProfile.quality(this);
        if (motionEnabled() && q != 0) {
            incoming.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    if(incoming.getViewTreeObserver().isAlive()) incoming.getViewTreeObserver().removeOnPreDrawListener(this);
                    if(incoming != layout || !incoming.isAttachedToWindow()) return true;
                    int visible = Math.max(scroll.getHeight(), dp(320));
                    int n = 0;
                    for(int i=0;i<incoming.getChildCount();i++) {
                        View child=incoming.getChildAt(i);
                        if(child.getVisibility()!=View.VISIBLE || child.getTop()>visible) continue;
                        child.animate().cancel();
                        boolean premium=q==2||q==4;
                        child.setAlpha(premium?.15f:.55f);
                        child.setTranslationY(dp((backwards?-1:1)*(premium?14:6)));
                        child.setScaleX(premium?.965f:1f); child.setScaleY(premium?.965f:1f);
                        child.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                            .setStartDelay(Math.min(110,n++*(q==4?19:12)))
                            .setDuration(q==4?420:q==2?340:190)
                            .setInterpolator(new android.view.animation.PathInterpolator(.2f,.75f,.18f,1f)).start();
                    }
                    return true;
                }
            });
        }
    }

    // ==========================================
    // SETTINGS HOMEPAGE
    // ==========================================

    private void home() {

        history.clear();
        page("Settings");

        cards.clear();
        keywords.clear();

        if (spaceMode && showDeviceCard) spaceDashboard();
        EditText search = new EditText(this);

        search.setSingleLine(true);
        search.setTextSize(16);
        search.setTextColor(TEXT);
        search.setHintTextColor(SECONDARY);
        search.setHint("⌕   Search settings");
        search.setContentDescription("Search ByteFix settings");
        search.setPadding(dp(20), dp(16), dp(20), dp(16));
        search.setBackground(round(CARD, 32));
        search.setElevation(dp(GraphicsProfile.quality(this)==4?4:0));

        layout.addView(search, spacing(16));
        if (spaceMode) spaceTiles();

        if (showDeviceCard && !spaceMode) {
            deviceHero();
        }

        section(spaceMode ? "SPACE SERVICES" : "BYTEFIX SIGNATURE");
        category("▦", "#635BEA", "Launchers", "Galaxy Home, Space UI and console simulators", false);
        category("↻", "#3978FF", "Software update", "Version and release channel", false);
        category("◉", "#3978FF", "Global Status Bar", "Optional supplementary overlay", false);
        category("⚡", "#3978FF", "Launcher performance", "Device presets and five graphics levels", false);
        category("⌘", "#00A896", "Root", "Root console", true);

        category("✦", "#6757E8",
            "ByteFix Device Center",
            "Your device at a glance", false);

        category("◈", "#00A896",
            "ByteFix Live Diagnostics",
            "Battery, memory and storage", true);

        category("⚡", "#F5A623",
            "ByteFix Quick Controls",
            "Essential controls in one place", false);

        category("◉", "#E85C91",
            "ByteFix Personalization",
            "Make ByteFix yours", false);

        category("⌘", "#8754E8",
            "ByteFix Lab",
            "Experimental features", true);

        section("DEVICE SETTINGS");

        category("⌁", "#3478F6",
            "Connections",
            "Wi-Fi, Bluetooth and networks", false);

        category("♪", "#FF7043",
            "Sounds and vibration",
            "Volume and audio preferences", false);

        category("●", "#EF5350",
            "Notifications",
            "Notification preferences", false);

        category("☀", "#ECAF35",
            "Display",
            "Brightness and appearance", false);

        category("▣", "#26A69A",
            "Battery",
            "Power and charging information", false);

        category("▤", "#8257D9",
            "Storage",
            "Internal storage management", false);

        category("▦", "#4285F4",
            "Apps",
            "Application information", true);

        category("◆", "#607D8B",
            "Security",
            "Device protection and status", false);

        category("◎", "#55B66B",
            "Location",
            "Location services", false);

        section("SYSTEM SETTINGS");

        category("⚙", "#78909C",
            "General management",
            "Language, date and time", false);

        category("A", "#AB47BC",
            "Accessibility",
            "Interface accessibility", false);

        category("▧", "#3478F6",
            "Hardware diagnostics",
            "Processor and memory", false);

        category("◈", "#00A896",
            "Screen information",
            "Resolution and refresh rate", false);

        category("⌘", "#7955D9",
            "Developer tools",
            "Android runtime and build", true);

        category("⟳", "#FF7043",
            "System status",
            "Uptime and operating system", false);

        category("ⓘ", "#607D8B",
            "About phone",
            "Hardware and software information", false);

        category("✦", "#6757E8",
            "About ByteFix",
            "Version, credits and release notes", false);

        TextView footer = text(
            "B Y T E F I X\n\n" +
            "Designed for a better device experience.\n" +
            VERSION + "  •  Build " + BUILD_NUMBER,
            12, SECONDARY
        );

        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(32), 0, dp(20));

        layout.addView(footer);

        search.addTextChangedListener(new TextWatcher() {

            public void beforeTextChanged(
                CharSequence s, int start, int count, int after
            ) {}

            public void onTextChanged(
                CharSequence s, int start, int before, int count
            ) {

                String query = s.toString()
                    .toLowerCase(Locale.ROOT);

                for (int i = 0; i < cards.size(); i++) {

                    cards.get(i).setVisibility(
                        keywords.get(i).contains(query)
                        ? View.VISIBLE : View.GONE
                    );
                }
            }

            public void afterTextChanged(Editable e) {}
        });
    }

    // ==========================================
    // SIGNATURE DEVICE CARD
    // ==========================================

    private void deviceHero() {

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(22), dp(24), dp(22), dp(24));

        GradientDrawable gradient = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {
                ACCENT,
                Color.parseColor("#4732B8")
            }
        );

        gradient.setCornerRadius(dp(30));
        hero.setBackground(gradient);

        hero.addView(badge("YOUR DEVICE", 0x35FFFFFF));
        hero.setElevation(dp(GraphicsProfile.quality(this)==4?8:2));

        TextView device = text(
            Build.MANUFACTURER.toUpperCase(Locale.ROOT)
            + " " + Build.MODEL,
            25, Color.WHITE
        );

        device.setTypeface(null, Typeface.BOLD);
        device.setPadding(0, dp(16), 0, dp(8));

        hero.addView(device);

        hero.addView(text(
            "Android " + Build.VERSION.RELEASE,
            15, Color.WHITE
        ));

        hero.addView(text(
            "\nBattery  •  " + (batteryLevel()>=0 && batteryLevel()<=100 ? batteryLevel()+"%" : "Unavailable"),
            15, Color.WHITE
        ));

        ProgressBar batteryBar = new ProgressBar(
            this, null,
            android.R.attr.progressBarStyleHorizontal
        );

        batteryBar.setMax(100);
        batteryBar.setProgress(batteryLevel());

        batteryBar.setProgressTintList(
            ColorStateList.valueOf(Color.WHITE)
        );

        hero.addView(batteryBar);

        hero.addView(text(
            "\nTap to explore your device  ›",
            13, Color.WHITE
        ));

        pressMotion(hero);
        hero.setOnClickListener(v -> { if (!currentPage.equals("ByteFix Device Center")) navigate("ByteFix Device Center"); });

        layout.addView(hero, spacing(20));
    }

    // ==========================================
    // NAVIGATION
    // ==========================================

    private void navigate(String name) {
        if (name.equals(currentPage)) return;
        history.push(currentPage);
        openPage(name);
    }

    private void goBack() {

        if (history.isEmpty()) {
            home();
            return;
        }

        String previous = history.pop();
        reverseMotion = true;

        if (previous.equals("Settings")) {
            home();
        } else {
            openPage(previous);
        }
    }

    // ==========================================
    // INTERNAL SETTINGS PAGES
    // ==========================================

    private void openPage(String name) {

        page(name);

        switch (name) {
            case "Software update": {
                section("BYTEFIX SPACE OS");
                info("Installed version", VERSION);
                info("Build", BUILD_NUMBER);
                info("Update channel", "Beta");
                row("Check for updates", "Open GitHub Releases", () -> startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/ByteFix25/ByteFix-Ultra/releases"))));
                break;
            }
            case "Root": {
                Button start = new Button(this);
                start.setText("Start root");
                layout.addView(start, spacing(10));
                TextView terminal = text("", 12, 0xFF55FF88);
                terminal.setTypeface(Typeface.MONOSPACE);
                terminal.setPadding(dp(10),dp(10),dp(10),dp(10));
                ScrollView console = new ScrollView(this);
                console.setBackground(round(0xFF080D09,16));
                console.addView(terminal);
                layout.addView(console,new LinearLayout.LayoutParams(-1,dp(320)));
                android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
                String[] modules = {"kernel", "scheduler", "memory", "display", "runtime", "storage", "graphics", "session", "cache", "virtual bus"};
                String[] messages = {"[OK] check passed", "[KERNEL] Virtual tick", "[WARN] queue busy", "[RETRY] Simulated timeout", "[MEM] Virtual address", "[INFO] module online"};
                int[] colors = {0xFF55FF88,0xFF55FF88,0xFF55FF88,0xFFFF5555,0xFF55FF88,0xFF55FF88};
                java.util.ArrayDeque<android.text.SpannableString> buffer = new java.util.ArrayDeque<>();
                java.util.Random random = new java.util.Random();
                Button reboot = new Button(this);
                reboot.setVisibility(View.GONE);
                Runnable playback = new Runnable() {
                    int index = 0;
                    public void run() {
                        if (isFinishing() || isDestroyed() || !terminal.isAttachedToWindow() || !currentPage.equals("Root")) return;
                        int count = 1;
                        for(int j=0;j<count;j++) {
                            int n = index++;
                            int type = random.nextInt(100) < 8 ? 3 : new int[]{0,1,2,4,5}[random.nextInt(5)];
                            String line = String.format(Locale.ROOT,"%06d %s: %s 0x%08X\n",n+1,modules[(n/6)%modules.length],messages[type],random.nextInt());
                            android.text.SpannableString colored = new android.text.SpannableString(line);
                            colored.setSpan(new android.text.style.ForegroundColorSpan(colors[type]),0,line.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            buffer.addLast(colored);
                        }
                        while(buffer.size()>50) buffer.removeFirst();
                        android.text.SpannableStringBuilder output = new android.text.SpannableStringBuilder();
                        for(android.text.SpannableString line:buffer) output.append(line);
                        if (index >= 50) output.append("[ROOT DONE — RESTART]\n");
                        else output.append("▌");
                        terminal.setText(output);
                        console.post(() -> console.fullScroll(View.FOCUS_DOWN));
                        if (index < 50) handler.postDelayed(this, index < 10 ? 800 : 80);
                        else reboot.setVisibility(View.VISIBLE);
                    }
                };
                start.setOnClickListener(v -> { start.setEnabled(false); handler.postDelayed(playback, 800); });
                reboot.setText("Reboot into ByteFix OS");
                reboot.setOnClickListener(v -> { handler.removeCallbacks(playback); home(); });
                layout.addView(reboot, spacing(10));
                break;
            }
            case "Global Status Bar": {
                section("OPTIONAL STATUS STRIP");
                info("Scope", "Separate strip; Android retains its native status bar. Some apps block overlays.");
                row("Grant overlay permission", "Android display over other apps", () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:"+getPackageName()))));
                row("Enable global status bar", "Shows a non-touchable status strip", () -> {
                    if(!Settings.canDrawOverlays(this)){Toast.makeText(this,"Grant overlay permission first",Toast.LENGTH_LONG).show();return;}
                    startForegroundService(new Intent(this,GlobalStatusService.class));
                });
                row("Disable global status bar", "Remove the strip immediately", () -> stopService(new Intent(this,GlobalStatusService.class)));
                break;
            }
            case "Launcher performance": {
                android.content.SharedPreferences prefs = getSharedPreferences("LauncherActivity", MODE_PRIVATE);
                int selected = GraphicsProfile.quality(this);
                section("DEVICE OPTIMIZATION");
                row("Choose your device", "Change device preset", () -> GraphicsProfile.choose(this, () -> openPage("Launcher performance")));
                info("Detected device", android.os.Build.MODEL);
                for (int i=0;i<GraphicsProfile.DEVICES.length;i++) {
                    final int choice=i;
                    row((GraphicsProfile.device(this)==i?"✓  ":"")+GraphicsProfile.DEVICES[i],
                        i==0?"Detect model automatically":i==1?"Small caches / up to 60 FPS":i==4?"Large caches / 120 FPS ceiling":"Medium caches / 60 FPS ceiling", () -> {
                        prefs.edit().putInt("devicePreset",choice).putBoolean("deviceChosen52",choice!=0).apply();
                        prefs.edit().putInt("performance313",GraphicsProfile.recommended(this)).apply();
                        openPage("Launcher performance");
                    });
                }
                section("GRAPHICS QUALITY");
                String[] details = {"Flat cards / no press motion / 30 FPS", "Gradients / light motion / 60 FPS", "Glass-inspired gradients / layered motion / up to 120 FPS", "Metallic gradients / 30 FPS", "Rich highlights / deeper shadows / cinematic motion / up to 120 FPS"};
                for (int index : new int[]{0,3,1,2,4}) {
                    final int choice=index;
                    row((selected==index?"✓  ":"")+GraphicsProfile.NAMES[index],details[index],()->{
                        prefs.edit().putInt("performance313",choice).apply();
                        openPage("Launcher performance");
                    });
                }
                section("ABOUT PERFORMANCE");
                info("Device ceiling",GraphicsProfile.cap(this)+" FPS target, limited by display and workload");
                info("Scope","ByteFix Settings and launcher; not system-wide tuning");
                row("Return to launcher","Preview graphics profile",()->startActivity(new Intent(this,LauncherActivity.class)));
                break;
            }


            case "ByteFix Device Center":

                deviceHero();

                section("DEVICE OVERVIEW");

                info("Device model", Build.MODEL);
                info("Android version", Build.VERSION.RELEASE);
                info("Battery level", batteryLevel() + "%");

                memoryDetails();
                storageDetails();

                section("SIGNATURE TOOLS");

                row("Device availability score",
                    "Memory and storage availability",
                    () -> navigate("ByteFix Device Score"));

                row("Live diagnostics",
                    "View current device readings",
                    () -> navigate("ByteFix Live Diagnostics"));

                row("Hardware information",
                    "Explore your device hardware",
                    () -> navigate("Hardware diagnostics"));

                break;

            case "ByteFix Live Diagnostics":

                betaNotice(
                    "Diagnostic readings are experimental " +
                    "and refresh when requested."
                );

                section("BATTERY MONITOR");
                batteryDetails();

                section("MEMORY MONITOR");
                memoryDetails();

                section("STORAGE MONITOR");
                storageDetails();

                row("Refresh all readings",
                    "Collect updated information",
                    () -> openPage("ByteFix Live Diagnostics"));

                break;

            case "ByteFix Device Score":

                betaNotice(
                    "This is an experimental availability score, " +
                    "not a hardware benchmark."
                );

                ActivityManager scoreManager =
                    (ActivityManager) getSystemService(
                        Context.ACTIVITY_SERVICE
                    );

                ActivityManager.MemoryInfo scoreMemory =
                    new ActivityManager.MemoryInfo();

                scoreManager.getMemoryInfo(scoreMemory);

                StatFs scoreStorage = new StatFs(
                    Environment.getDataDirectory().getPath()
                );

                double ramFree =
                    scoreMemory.totalMem > 0 ?
                    scoreMemory.availMem * 100.0 /
                    scoreMemory.totalMem : 0;

                double diskFree =
                    scoreStorage.getTotalBytes() > 0 ?
                    scoreStorage.getAvailableBytes() * 100.0 /
                    scoreStorage.getTotalBytes() : 0;

                int score = (int)((ramFree + diskFree) / 2);

                info("Availability score", score + " / 100");
                progress(score);

                info("Available memory",
                    String.format(Locale.US, "%.1f%%", ramFree));

                info("Available storage",
                    String.format(Locale.US, "%.1f%%", diskFree));

                info("Scoring method",
                    "Average of available RAM and storage percentages.");

                break;

            case "ByteFix Quick Controls":

                section("AUDIO");

                volume("Media volume", AudioManager.STREAM_MUSIC);
                volume("Ringtone volume", AudioManager.STREAM_RING);
                volume("Alarm volume", AudioManager.STREAM_ALARM);

                section("DISPLAY");

                brightness();

                toggle("ByteFix dark mode", darkMode, checked -> {
                    darkMode = checked;
                    saveBoolean("darkMode", checked);
                    openPage("ByteFix Quick Controls");
                });

                section("WIRELESS");

                row("Internet control panel",
                    "Android system popup",
                    () -> system("android.settings.panel.action.INTERNET_CONNECTIVITY"));

                break;

            case "Space Observatory":
                section("DEVICE TELEMETRY / SNAPSHOT");
                spaceMeters();
                section("POWER"); batteryDetails();
                section("MEMORY"); memoryDetails();
                section("STORAGE"); storageDetails();
                row("Refresh telemetry", "Collect a new snapshot", () -> openPage("Space Observatory"));
                break;
            case "Space Control Center":
                section("QUICK ACCESS");
                row("Internet", "Android connectivity panel", () -> system("android.settings.panel.action.INTERNET_CONNECTIVITY"));
                row("Bluetooth", "Android Bluetooth controls", () -> system("android.settings.BLUETOOTH_SETTINGS"));
                brightness();
                section("AUDIO MIXER");
                volume("Media", AudioManager.STREAM_MUSIC);
                volume("Ringtone", AudioManager.STREAM_RING);
                volume("Alarm", AudioManager.STREAM_ALARM);
                break;
            case "Space Studio":
                section("WORKSPACE");
                row("Interface and rendering", "Choose your visual experience", () -> navigate("Interface selection"));
                row("Accent and accessibility", "Personalize your workspace", () -> navigate("ByteFix Personalization"));
                row("Display tests", "Inspect screen colors", () -> navigate("Display laboratory"));
                row("Space Observatory", "Device telemetry", () -> navigate("Space Observatory"));
                row("Return to Signature", "Restore the original interface", () -> selectSpace(false));
                break;
            case "Launchers":
                section("HOME EXPERIENCES");
                row("Galaxy Home", "Samsung-inspired home screen and app drawer", () -> startActivity(new Intent(this,LauncherActivity.class)));
                row("Space UI 2", "Futuristic dashboard and controls", () -> selectSpace(true));
                row("ByteFix Signature", "Original settings experience", () -> selectSpace(false));
                section("SIMULATORS");
                row("PS4 Mode (Beta, may lag)", "Landscape console interface and arcade", () -> startActivity(new Intent(this,ConsoleActivity.class)));
                row("Root — Demo", "Simulated terminal; does not root Android", () -> navigate("Root"));
                section("CUSTOMIZATION");
                row("Default home app", "Choose the Android home launcher", () -> system(android.provider.Settings.ACTION_HOME_SETTINGS));
                row("Performance and device", "Configure rendering", () -> navigate("Launcher performance"));
                break;
            case "Interface selection":
                betaNotice("Space UI 2 is an in-app workspace. Android itself is unchanged.");
                info("Active interface", spaceMode ? "Space UI 2" : "Signature");
                row("ByteFix Signature", "Original interface", () -> selectSpace(false));
                row("ByteFix Space UI 2", "Premium dashboard and navigation", () -> selectSpace(true));
                row("PS4 Mode (Beta, may lag)", "Console-style home and settings preview", () -> startActivity(new Intent(this, ConsoleActivity.class)));
                section("SPACE PERFORMANCE");
                for (String quality : new String[]{"Eco", "Balanced", "Ultra"}) {
                    row(quality + (quality.equals(spaceQuality) ? "  ✓" : ""),
                        quality.equals("Eco") ? "Flat cards, no transitions" : quality.equals("Ultra") ? "Enhanced card highlights (BETA)" : "Lightweight gradients and transitions",
                        () -> { spaceQuality = quality; getPreferences(0).edit().putString("spaceQuality", quality).apply(); openPage("Interface selection"); });
                }
                break;

            case "ByteFix Personalization":
                betaRow("Interface selection", "Signature / Space UI 2", () -> navigate("Interface selection"));

                section("APPEARANCE");

                toggle("Dark mode", darkMode, checked -> {
                    darkMode = checked;
                    saveBoolean("darkMode", checked);
                    openPage("ByteFix Personalization");
                });

                toggle("Interface animations", animations, checked -> {
                    animations = checked;
                    saveBoolean("animations", checked);
                });

                toggle("Compact layout", compactMode, checked -> {
                    compactMode = checked;
                    saveBoolean("compactMode", checked);
                });

                toggle("Show device card", showDeviceCard, checked -> {
                    showDeviceCard = checked;
                    saveBoolean("showDeviceCard", checked);
                });

                section("SIGNATURE ACCENT COLORS");

                colorOption("Electric Blue", "#3978FF");
                colorOption("Royal Purple", "#8754E8");
                colorOption("Emerald Green", "#00A878");
                colorOption("Crimson Red", "#E53935");
                colorOption("Sunset Orange", "#FF7043");
                colorOption("Cyber Pink", "#E85C91");
                colorOption("Ocean Cyan", "#00A9C7");

                section("RESET");

                row("Restore default appearance",
                    "Reset ByteFix personalization",
                    () -> confirmReset());

                break;

            case "ByteFix Lab":

                betaNotice(
                    "Welcome to ByteFix Lab. " +
                    "Features here are experimental."
                );

                betaRow("Device availability score",
                    "Experimental device statistics",
                    () -> navigate("ByteFix Device Score"));

                betaRow("Live diagnostics",
                    "Detailed device readings",
                    () -> navigate("ByteFix Live Diagnostics"));

                betaRow("Display laboratory",
                    "Test colors and display information",
                    () -> navigate("Display laboratory"));

                betaRow("Developer information",
                    "Inspect Android build properties",
                    () -> navigate("Developer tools"));

                betaRow("Interface preview",
                    "Preview ByteFix components",
                    () -> navigate("Interface preview"));

                break;

            case "Display laboratory":

                betaNotice("Experimental display tools.");

                row("Red screen test", "Test red pixels",
                    () -> colorTest(Color.RED));

                row("Green screen test", "Test green pixels",
                    () -> colorTest(Color.GREEN));

                row("Blue screen test", "Test blue pixels",
                    () -> colorTest(Color.BLUE));

                row("White screen test", "Test bright pixels",
                    () -> colorTest(Color.WHITE));

                row("Black screen test", "Test dark pixels",
                    () -> colorTest(Color.BLACK));

                row("Screen specifications",
                    "Resolution and refresh rate",
                    () -> navigate("Screen information"));

                break;

            case "Interface preview":

                betaNotice("ByteFix component laboratory.");

                info("Information card",
                    "ByteFix Signature Design");

                progress(65);

                toggle("Example switch", true, checked -> {});

                row("Example dialog", "Preview a dialog",
                    () -> new AlertDialog.Builder(this)
                        .setTitle("ByteFix")
                        .setMessage("Signature interface preview.")
                        .setPositiveButton("Close", null)
                        .show());

                break;

            case "Connections":

                section("WIRELESS CONNECTIONS");

                row("Wi-Fi", "Wireless network controls",
                    () -> navigate("Wi-Fi"));

                row("Bluetooth", "Bluetooth device controls",
                    () -> navigate("Bluetooth"));

                row("Mobile networks", "Mobile network preferences",
                    () -> navigate("Mobile networks"));

                row("Airplane mode", "Wireless radio status",
                    () -> navigate("Airplane mode"));

                row("Data saver", "Background data status",
                    () -> navigate("Data saver"));

                row("Network information", "Connection details",
                    () -> navigate("Network information"));

                break;

            case "Wi-Fi":

                section("WI-FI CONTROLS");

                info("Wireless networking",
                    getPackageManager().hasSystemFeature(
                        "android.hardware.wifi"
                    ) ? "Supported" : "Unavailable");

                row("Wi-Fi control panel",
                    "Open Android's compact Wi-Fi popup",
                    () -> system("android.settings.panel.action.WIFI"));

                row("Network information",
                    "View connection details",
                    () -> navigate("Network information"));

                break;

            case "Bluetooth":

                section("BLUETOOTH");

                info("Bluetooth hardware",
                    getPackageManager().hasSystemFeature(
                        "android.hardware.bluetooth"
                    ) ? "Supported" : "Unavailable");

                info("Bluetooth Low Energy",
                    getPackageManager().hasSystemFeature(
                        "android.hardware.bluetooth_le"
                    ) ? "Supported" : "Unavailable");

                row("Manage Bluetooth devices",
                    "Requires Android system settings",
                    () -> system("android.settings.BLUETOOTH_SETTINGS"));

                break;

            case "Mobile networks":

                section("MOBILE NETWORKS");

                info("Cellular hardware",
                    getPackageManager().hasSystemFeature(
                        "android.hardware.telephony"
                    ) ? "Supported" : "Unavailable");

                row("Mobile network controls",
                    "Requires Android system settings",
                    () -> system("android.settings.WIRELESS_SETTINGS"));

                break;

            case "Airplane mode":

                int airplane = Settings.Global.getInt(
                    getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON, 0
                );

                info("Current status",
                    airplane == 1 ? "Enabled" : "Disabled");

                row("Change airplane mode",
                    "Protected Android control",
                    () -> system("android.settings.AIRPLANE_MODE_SETTINGS"));

                break;

            case "Data saver":

                android.net.ConnectivityManager dataManager =
                    (android.net.ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);

                int restriction =
                    dataManager.getRestrictBackgroundStatus();

                info("Background data restriction",
                    restriction == 3 ? "Enabled" :
                    restriction == 2 ? "Whitelisted" : "Disabled");

                row("Data usage controls",
                    "Open Android system controls",
                    () -> system("android.settings.DATA_USAGE_SETTINGS"));

                break;

            case "Network information":

                networkDetails();

                row("Refresh network information",
                    "Update connection status",
                    () -> openPage("Network information"));

                break;

            case "Sounds and vibration":

                section("VOLUME");

                volume("Media volume", AudioManager.STREAM_MUSIC);
                volume("Ringtone volume", AudioManager.STREAM_RING);
                volume("Notification volume",
                    AudioManager.STREAM_NOTIFICATION);
                volume("Alarm volume", AudioManager.STREAM_ALARM);

                section("AUDIO INFORMATION");

                AudioManager audioInfo = (AudioManager)
                    getSystemService(Context.AUDIO_SERVICE);

                int mode = audioInfo.getRingerMode();

                info("Ringer mode",
                    mode == AudioManager.RINGER_MODE_NORMAL
                    ? "Normal" :
                    mode == AudioManager.RINGER_MODE_VIBRATE
                    ? "Vibrate" : "Silent");

                row("Advanced sound settings",
                    "Protected Android audio controls",
                    () -> system("android.settings.SOUND_SETTINGS"));

                break;

            case "Notifications":

                section("BYTEFIX NOTIFICATIONS");

                android.app.NotificationManager notifications =
                    (android.app.NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);

                info("ByteFix notification permission",
                    notifications.areNotificationsEnabled()
                    ? "Enabled" : "Disabled");

                row("Manage ByteFix notifications",
                    "Android application notification controls",
                    () -> {

                        Intent intent = new Intent(
                            Settings.ACTION_APP_NOTIFICATION_SETTINGS
                        );

                        intent.putExtra(
                            Settings.EXTRA_APP_PACKAGE,
                            getPackageName()
                        );

                        startActivity(intent);
                    });

                row("Manage other app notifications",
                    "Requires Android system settings",
                    () -> system(
                        "android.settings.ALL_APPS_NOTIFICATION_SETTINGS"
                    ));

                break;

            case "Display":
                row("ByteFix Space UI 2", "Switch interface and performance mode", () -> navigate("Interface selection"));

                section("APPEARANCE");

                toggle("ByteFix dark mode", darkMode, checked -> {
                    darkMode = checked;
                    saveBoolean("darkMode", checked);
                    openPage("Display");
                });

                brightness();

                section("SCREEN");

                int timeout = Settings.System.getInt(
                    getContentResolver(),
                    Settings.System.SCREEN_OFF_TIMEOUT, 30000
                );

                info("System screen timeout",
                    timeout / 1000 + " seconds");

                row("Screen information",
                    "Resolution, density and refresh rate",
                    () -> navigate("Screen information"));

                betaRow("Display laboratory",
                    "Experimental display tests",
                    () -> navigate("Display laboratory"));

                row("System display controls",
                    "Global brightness and screen timeout",
                    () -> system("android.settings.DISPLAY_SETTINGS"));

                break;

            case "Battery":

                section("POWER INFORMATION");
                batteryDetails();

                section("POWER MANAGEMENT");

                android.os.PowerManager power =
                    (android.os.PowerManager)
                    getSystemService(Context.POWER_SERVICE);

                info("Battery saver",
                    power.isPowerSaveMode() ? "Enabled" : "Disabled");

                row("Refresh battery readings",
                    "Collect updated battery information",
                    () -> openPage("Battery"));

                row("System battery saver",
                    "Protected Android power controls",
                    () -> system("android.settings.BATTERY_SAVER_SETTINGS"));

                break;

            case "Storage":

                section("INTERNAL DATA STORAGE");
                storageDetails();

                row("Refresh storage information",
                    "Update available storage",
                    () -> openPage("Storage"));

                break;

            case "Apps":

                betaNotice(
                    "Android limits which installed applications " +
                    "ByteFix can inspect."
                );

                info("Application name", "ByteFix Settings");
                info("Package name", getPackageName());
                info("Version", VERSION);
                info("Target Android API", "35");

                row("ByteFix application details",
                    "Android app management",
                    () -> {

                        Intent intent = new Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        );

                        intent.setData(android.net.Uri.parse(
                            "package:" + getPackageName()
                        ));

                        startActivity(intent);
                    });

                row("Manage installed applications",
                    "Requires Android system settings",
                    () -> system("android.settings.APPLICATION_SETTINGS"));

                break;

            case "Security":

                android.app.KeyguardManager keyguard =
                    (android.app.KeyguardManager)
                    getSystemService(Context.KEYGUARD_SERVICE);

                info("Secure screen lock",
                    keyguard.isDeviceSecure()
                    ? "Configured" : "Not configured");

                info("Android security patch",
                    Build.VERSION.SECURITY_PATCH);

                info("Build type", Build.TYPE);

                row("Device security controls",
                    "Screen lock and security",
                    () -> system("android.settings.SECURITY_SETTINGS"));

                break;

            case "Location":

                android.location.LocationManager location =
                    (android.location.LocationManager)
                    getSystemService(Context.LOCATION_SERVICE);

                info("Location services",
                    location.isLocationEnabled()
                    ? "Enabled" : "Disabled");

                info("GPS hardware",
                    getPackageManager().hasSystemFeature(
                        "android.hardware.location.gps"
                    ) ? "Supported" : "Unavailable");

                row("Manage location services",
                    "Protected Android control",
                    () -> system("android.settings.LOCATION_SOURCE_SETTINGS"));

                break;

            case "General management":

                info("System language",
                    Locale.getDefault().getDisplayLanguage());

                info("Country",
                    Locale.getDefault().getDisplayCountry());

                info("Time zone",
                    java.util.TimeZone.getDefault().getID());

                row("Date and time",
                    "Android system clock controls",
                    () -> system("android.settings.DATE_SETTINGS"));

                row("System language",
                    "Android language controls",
                    () -> system("android.settings.LOCALE_SETTINGS"));

                break;

            case "Accessibility":

                section("BYTEFIX ACCESSIBILITY");

                toggle("Reduce interface animations",
                    !animations, checked -> {

                        animations = !checked;
                        saveBoolean("animations", animations);
                    });

                toggle("Compact interface", compactMode, checked -> {
                    compactMode = checked;
                    saveBoolean("compactMode", checked);
                });

                row("Android accessibility",
                    "System-wide accessibility controls",
                    () -> system("android.settings.ACCESSIBILITY_SETTINGS"));

                break;

            case "Hardware diagnostics":

                section("PROCESSOR");

                info("Hardware platform", Build.HARDWARE);
                info("Board", Build.BOARD);

                info("Available CPU cores",
                    String.valueOf(
                        Runtime.getRuntime().availableProcessors()
                    ));

                info("Supported CPU architectures",
                    String.join(", ", Build.SUPPORTED_ABIS));

                section("MEMORY");
                memoryDetails();

                section("HARDWARE FEATURES");

                hardwareFeature("Camera",
                    "android.hardware.camera");

                hardwareFeature("GPS",
                    "android.hardware.location.gps");

                hardwareFeature("NFC",
                    "android.hardware.nfc");

                hardwareFeature("Bluetooth",
                    "android.hardware.bluetooth");

                hardwareFeature("Accelerometer",
                    "android.hardware.sensor.accelerometer");

                hardwareFeature("Gyroscope",
                    "android.hardware.sensor.gyroscope");

                hardwareFeature("Fingerprint reader",
                    "android.hardware.fingerprint");

                break;

            case "Screen information":

                android.util.DisplayMetrics metrics =
                    new android.util.DisplayMetrics();

                getWindowManager().getDefaultDisplay()
                    .getRealMetrics(metrics);

                info("Resolution",
                    metrics.widthPixels + " × " +
                    metrics.heightPixels);

                info("Pixel density",
                    metrics.densityDpi + " dpi");

                info("Refresh rate",
                    getWindowManager().getDefaultDisplay()
                        .getRefreshRate() + " Hz");

                info("Display scaling",
                    String.valueOf(metrics.density));

                info("Horizontal DPI",
                    String.valueOf(metrics.xdpi));

                info("Vertical DPI",
                    String.valueOf(metrics.ydpi));

                info("Orientation",
                    metrics.widthPixels > metrics.heightPixels
                    ? "Landscape" : "Portrait");

                break;

            case "Developer tools":

                betaNotice("Read-only Android developer information.");

                section("ANDROID BUILD");

                info("API level", "" + Build.VERSION.SDK_INT);
                info("Build ID", Build.ID);
                info("Build type", Build.TYPE);
                info("Build tags", Build.TAGS);
                info("Build display", Build.DISPLAY);
                info("Build fingerprint", Build.FINGERPRINT);

                section("RUNTIME");

                info("Java version",
                    System.getProperty("java.version", "Unknown"));

                info("Virtual machine",
                    System.getProperty("java.vm.name", "Unknown"));

                info("Architecture",
                    System.getProperty("os.arch", "Unknown"));

                info("Kernel",
                    System.getProperty("os.version", "Unknown"));

                section("BYTEFIX ENGINE");

                info("Interface engine", "ByteFix Native UI");
                info("Release channel", "Experimental Beta");
                info("Root required", "No");
                info("Build number", BUILD_NUMBER);

                break;

            case "System status":

                long seconds = SystemClock.elapsedRealtime() / 1000;

                info("Device uptime",
                    seconds / 3600 + " hours, " +
                    (seconds % 3600) / 60 + " minutes");

                info("Android version", Build.VERSION.RELEASE);

                info("Kernel version",
                    System.getProperty("os.version", "Unknown"));

                info("Security patch",
                    Build.VERSION.SECURITY_PATCH);

                info("Current time",
                    new java.text.SimpleDateFormat(
                        "hh:mm:ss a", Locale.getDefault()
                    ).format(new java.util.Date()));

                row("Refresh system status",
                    "Update system information",
                    () -> openPage("System status"));

                break;

            case "About phone":

                deviceHero();

                section("DEVICE INFORMATION");

                info("Manufacturer", Build.MANUFACTURER);
                info("Model", Build.MODEL);
                info("Brand", Build.BRAND);
                info("Device", Build.DEVICE);
                info("Product", Build.PRODUCT);
                info("Hardware", Build.HARDWARE);
                info("Board", Build.BOARD);

                section("SOFTWARE INFORMATION");

                info("Android version", Build.VERSION.RELEASE);
                info("Android API", "" + Build.VERSION.SDK_INT);
                info("Security patch", Build.VERSION.SECURITY_PATCH);
                info("Build number", Build.DISPLAY);

                section("HARDWARE");

                memoryDetails();
                storageDetails();

                break;

            case "About ByteFix":

                section("BYTEFIX SOFTWARE");

                info("Application", "ByteFix Settings");
                info("Version", VERSION);
                info("Build number", BUILD_NUMBER);
                info("Edition", "Space Evolution");
                info("Active interface", spaceMode ? "Space UI 2" : "Signature");
                info("Release channel", "BETA");
                info("Package", getPackageName());
                info("Developer", "ByteFix Software");

                section("RELEASE NOTES");

                info("v4.0", "Galaxy Evolution: layered drawer transitions, home pages and animated icons.");
                info("v1.0", "Space Evolution: Observatory, Control Center, Studio and redesigned dashboard.");
                info("v0.50", "Space UI 2, dashboard, navigation dock and performance modes.");
                info("v0.40",
                    "Signature features, ByteFix Lab, " +
                    "accent colors and expanded diagnostics.");

                info("v0.30",
                    "Hardware and system information.");

                info("v0.20",
                    "Internal navigation and dark mode.");

                info("v0.10",
                    "Search and functional settings shortcuts.");

                info("v0.01",
                    "Initial ByteFix developer preview.");

                break;
        }
    }

    // ==========================================
    // BATTERY DIAGNOSTICS
    // ==========================================

    private int batteryLevel() {

        BatteryManager manager = (BatteryManager)
            getSystemService(Context.BATTERY_SERVICE);

        return manager.getIntProperty(
            BatteryManager.BATTERY_PROPERTY_CAPACITY
        );
    }

    private void batteryDetails() {

        int level = batteryLevel();

        info("Battery percentage", level + "%");
        progress(level);

        Intent battery = registerReceiver(
            null,
            new IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        );

        if (battery == null) return;

        int temperature = battery.getIntExtra(
            BatteryManager.EXTRA_TEMPERATURE, -1
        );

        int voltage = battery.getIntExtra(
            BatteryManager.EXTRA_VOLTAGE, -1
        );

        int status = battery.getIntExtra(
            BatteryManager.EXTRA_STATUS, -1
        );

        int health = battery.getIntExtra(
            BatteryManager.EXTRA_HEALTH, -1
        );

        int plugged = battery.getIntExtra(
            BatteryManager.EXTRA_PLUGGED, 0
        );

        info("Battery temperature",
            temperature == -1 ? "Unavailable" :
            temperature / 10f + " °C");

        info("Battery voltage",
            voltage == -1 ? "Unavailable" :
            voltage / 1000f + " V");

        info("Charging status",
            status == BatteryManager.BATTERY_STATUS_CHARGING
            ? "Charging" :
            status == BatteryManager.BATTERY_STATUS_FULL
            ? "Fully charged" : "Not charging");

        String healthName;

        switch (health) {

            case BatteryManager.BATTERY_HEALTH_GOOD:
                healthName = "Good";
                break;

            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                healthName = "Overheating";
                break;

            case BatteryManager.BATTERY_HEALTH_DEAD:
                healthName = "Dead";
                break;

            case BatteryManager.BATTERY_HEALTH_COLD:
                healthName = "Cold";
                break;

            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                healthName = "Overvoltage";
                break;

            default:
                healthName = "Unknown";
        }

        info("Reported battery condition", healthName);

        String technology = battery.getStringExtra(
            BatteryManager.EXTRA_TECHNOLOGY
        );

        info("Battery technology",
            technology == null ? "Unknown" : technology);

        info("Power source",
            plugged == BatteryManager.BATTERY_PLUGGED_USB
            ? "USB" :
            plugged == BatteryManager.BATTERY_PLUGGED_AC
            ? "AC charger" :
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
            ? "Wireless charger" : "Battery");
    }

    // ==========================================
    // MEMORY DIAGNOSTICS
    // ==========================================

    private void memoryDetails() {

        ActivityManager manager = (ActivityManager)
            getSystemService(Context.ACTIVITY_SERVICE);

        ActivityManager.MemoryInfo memory =
            new ActivityManager.MemoryInfo();

        manager.getMemoryInfo(memory);

        long used = memory.totalMem - memory.availMem;

        int percent = memory.totalMem > 0 ?
            (int)(used * 100.0 / memory.totalMem) : 0;

        info("Total RAM", gb(memory.totalMem));
        info("Available RAM", gb(memory.availMem));
        info("Used RAM estimate", gb(used));

        info("Memory usage", percent + "%");
        progress(percent);

        info("Memory pressure",
            memory.lowMemory ? "High" : "Normal");
    }

    // ==========================================
    // STORAGE DIAGNOSTICS
    // ==========================================

    private void storageDetails() {

        StatFs storage = new StatFs(
            Environment.getDataDirectory().getPath()
        );

        long total = storage.getTotalBytes();
        long free = storage.getAvailableBytes();
        long used = total - free;

        int percent = total > 0 ?
            (int)(used * 100.0 / total) : 0;

        info("Data partition capacity", gb(total));
        info("Used storage estimate", gb(used));
        info("Available storage", gb(free));
        info("Storage usage", percent + "%");

        progress(percent);
    }

    // ==========================================
    // NETWORK DIAGNOSTICS
    // ==========================================

    private void networkDetails() {

        android.net.ConnectivityManager manager =
            (android.net.ConnectivityManager)
            getSystemService(Context.CONNECTIVITY_SERVICE);

        android.net.Network network =
            manager.getActiveNetwork();

        if (network == null) {
            info("Connection status", "Disconnected");
            return;
        }

        android.net.NetworkCapabilities caps =
            manager.getNetworkCapabilities(network);

        if (caps == null) {
            info("Connection status", "Unavailable");
            return;
        }

        info("Connection status", "Connected");

        String type = "Other";

        if (caps.hasTransport(
            android.net.NetworkCapabilities.TRANSPORT_WIFI
        )) {
            type = "Wi-Fi";
        } else if (caps.hasTransport(
            android.net.NetworkCapabilities.TRANSPORT_CELLULAR
        )) {
            type = "Mobile data";
        } else if (caps.hasTransport(
            android.net.NetworkCapabilities.TRANSPORT_ETHERNET
        )) {
            type = "Ethernet";
        }

        info("Connection type", type);

        info("Internet validation",
            caps.hasCapability(
                android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED
            ) ? "Validated" : "Not validated");

        info("Estimated download bandwidth",
            caps.getLinkDownstreamBandwidthKbps() + " Kbps");

        info("Estimated upload bandwidth",
            caps.getLinkUpstreamBandwidthKbps() + " Kbps");

        info("Metered connection",
            manager.isActiveNetworkMetered() ? "Yes" : "No");
    }

    // ==========================================
    // AUDIO CONTROL ENGINE
    // ==========================================

    private void volume(String name, int stream) {

        AudioManager audio = (AudioManager)
            getSystemService(Context.AUDIO_SERVICE);

        LinearLayout box = panel();

        int max = audio.getStreamMaxVolume(stream);
        int current = audio.getStreamVolume(stream);

        TextView label = text(
            name + "  •  " + current + "/" + max,
            16, TEXT
        );

        box.addView(label);

        SeekBar slider = new SeekBar(this);

        slider.setMax(max);
        slider.setProgress(current);

        slider.setProgressTintList(
            ColorStateList.valueOf(ACCENT)
        );

        slider.setThumbTintList(
            ColorStateList.valueOf(ACCENT)
        );

        slider.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                public void onProgressChanged(
                    SeekBar bar, int value, boolean user
                ) {

                    if (!user) return;

                    try {

                        audio.setStreamVolume(stream, value, 0);

                        label.setText(
                            name + "  •  " +
                            audio.getStreamVolume(stream) +
                            "/" + max
                        );

                    } catch (SecurityException e) {

                        toast("Android restricted this change");

                        bar.setProgress(
                            audio.getStreamVolume(stream)
                        );
                    }
                }

                public void onStartTrackingTouch(SeekBar bar) {}
                public void onStopTrackingTouch(SeekBar bar) {}
            }
        );

        box.addView(slider);
        layout.addView(box, spacing(12));
    }

    // ==========================================
    // BRIGHTNESS CONTROL ENGINE
    // ==========================================

    private void brightness() {

        LinearLayout box = panel();

        box.addView(text("ByteFix brightness", 17, TEXT));

        box.addView(text(
            "Changes brightness inside ByteFix only.",
            12, SECONDARY
        ));

        SeekBar slider = new SeekBar(this);
        slider.setMax(100);

        float current =
            getWindow().getAttributes().screenBrightness;

        int initial = current < 0 ? 50 :
            (int)(current * 100);

        slider.setProgress(initial);

        slider.setProgressTintList(
            ColorStateList.valueOf(ACCENT)
        );

        slider.setThumbTintList(
            ColorStateList.valueOf(ACCENT)
        );

        TextView percent = text(initial + "%", 13, SECONDARY);

        slider.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                public void onProgressChanged(
                    SeekBar bar, int value, boolean user
                ) {

                    if (!user) return;

                    WindowManager.LayoutParams params =
                        getWindow().getAttributes();

                    params.screenBrightness =
                        Math.max(0.05f, value / 100f);

                    getWindow().setAttributes(params);

                    percent.setText(value + "%");
                }

                public void onStartTrackingTouch(SeekBar bar) {}
                public void onStopTrackingTouch(SeekBar bar) {}
            }
        );

        box.addView(slider);
        box.addView(percent);

        Button reset = new Button(this);
        reset.setText("Use system brightness");

        reset.setOnClickListener(v -> {

            WindowManager.LayoutParams params =
                getWindow().getAttributes();

            params.screenBrightness = -1f;
            getWindow().setAttributes(params);

            percent.setText("System default");
        });

        box.addView(reset);

        layout.addView(box, spacing(12));
    }

    // ==========================================
    // DISPLAY TEST ENGINE
    // ==========================================

    private void colorTest(int color) {

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(color);

        TextView label = text(
            "Tap anywhere to exit",
            16,
            color == Color.BLACK ? Color.WHITE : Color.BLACK
        );

        FrameLayout.LayoutParams params =
            new FrameLayout.LayoutParams(-2, -2);

        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.bottomMargin = dp(35);

        screen.addView(label, params);

        screen.setOnClickListener(
            v -> openPage("Display laboratory")
        );

        setContentView(screen);
    }

    // ==========================================
    // PERSONALIZATION ENGINE
    // ==========================================

    private void colorOption(String name, String hex) {

        int color = Color.parseColor(hex);

        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(ripple());
        int quality=GraphicsProfile.quality(this);
        box.setElevation(dp(quality==4?7:quality==2?4:quality==1?2:quality==3?1:0));

        View sample = new View(this);
        sample.setBackground(round(color, 20));

        box.addView(sample, new LinearLayout.LayoutParams(
            dp(40), dp(40)
        ));

        TextView label = text("   " + name, 17, TEXT);

        box.addView(label, new LinearLayout.LayoutParams(
            0, -2, 1
        ));

        if (ACCENT == color) {
            box.addView(text("✓", 22, ACCENT));
        }

        box.setOnClickListener(v -> {

            ACCENT = color;

            getPreferences(0).edit()
                .putInt("accent", color).apply();

            openPage("ByteFix Personalization");
        });

        layout.addView(box, spacing(8));
    }

    private void confirmReset() {

        new AlertDialog.Builder(this)
            .setTitle("Reset ByteFix appearance?")
            .setMessage(
                "This only resets ByteFix preferences. " +
                "Your phone settings and files will not be changed."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset", (dialog, which) -> {

                getPreferences(0).edit().clear().apply();

                spaceMode = false;
                spaceQuality = "Balanced";
                darkMode = false;
                animations = true;
                compactMode = false;
                showDeviceCard = true;

                ACCENT = Color.parseColor("#3978FF");

                openPage("ByteFix Personalization");
            })
            .show();
    }

    private void saveBoolean(String key, boolean value) {

        getPreferences(0).edit()
            .putBoolean(key, value).apply();
    }

    // ==========================================
    // BYTEFIX DESIGN COMPONENTS
    // ==========================================

    private void category(
        String symbol,
        String color,
        String name,
        String description,
        boolean beta
    ) {

        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);

        int padding = compactMode ? 10 : 17;

        box.setPadding(
            dp(14), dp(padding), dp(14), dp(padding)
        );

        box.setBackground(ripple());
        int quality=GraphicsProfile.quality(this);
        box.setElevation(dp(quality==4?7:quality==2?4:quality==1?2:quality==3?1:0));

        TextView icon = text(symbol, 25, Color.WHITE);
        icon.setGravity(Gravity.CENTER);

        icon.setBackground(
            round(Color.parseColor(color), 15)
        );

        box.addView(icon, new LinearLayout.LayoutParams(
            dp(48), dp(48)
        ));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(13), 0, dp(6), 0);

        TextView title = text(name, 16, TEXT);
        title.setTypeface(null, Typeface.BOLD);

        words.addView(title);
        words.addView(text(description, 12, SECONDARY));

        box.addView(words, new LinearLayout.LayoutParams(
            0, -2, 1
        ));

        if (beta) {
            box.addView(badge("BETA", ACCENT));
        } else {
            box.addView(text("›", 24, SECONDARY));
        }

        pressMotion(box);
        box.setOnClickListener(v -> navigate(name));

        layout.addView(box, spacing(8));

        cards.add(box);

        keywords.add(
            (name + " " + description)
                .toLowerCase(Locale.ROOT)
        );
    }

    private void row(
        String name, String description, Runnable action
    ) {

        createRow(name, description, false, action);
    }

    private void betaRow(
        String name, String description, Runnable action
    ) {

        createRow(name, description, true, action);
    }

    private void createRow(
        String name,
        String description,
        boolean beta,
        Runnable action
    ) {

        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(ripple());
        int quality=GraphicsProfile.quality(this);
        box.setElevation(dp(quality==4?7:quality==2?4:quality==1?2:quality==3?1:0));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);

        TextView title = text(name, 16, TEXT);
        title.setTypeface(null, Typeface.BOLD);

        words.addView(title);
        words.addView(text(description, 12, SECONDARY));

        box.addView(words, new LinearLayout.LayoutParams(
            0, -2, 1
        ));

        if (beta) {
            box.addView(badge("BETA", ACCENT));
        } else {
            box.addView(text("›", 25, ACCENT));
        }

        pressMotion(box);
        box.setOnClickListener(v -> action.run());

        layout.addView(box, spacing(10));
    }

    private void info(String name, String value) {

        LinearLayout box = panel();

        box.addView(text(name, 12, SECONDARY));

        TextView data = text(value, 18, TEXT);
        data.setTypeface(null, Typeface.BOLD);
        data.setTextIsSelectable(true);

        data.setPadding(0, dp(5), 0, 0);

        box.addView(data);

        layout.addView(box, spacing(9));
    }

    private LinearLayout panel() {

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        int padding = compactMode ? 13 : 19;

        box.setPadding(
            dp(padding), dp(padding),
            dp(padding), dp(padding)
        );

        box.setBackground(round(CARD, 23));

        return box;
    }

    private void betaNotice(String message) {

        LinearLayout box = panel();

        box.addView(badge("EXPERIMENTAL BETA", ACCENT));

        TextView notice = text(message, 14, TEXT);
        notice.setPadding(0, dp(12), 0, 0);

        box.addView(notice);

        layout.addView(box, spacing(16));
    }

    private TextView badge(String label, int color) {

        TextView view = text(label, 10, Color.WHITE);

        view.setTypeface(null, Typeface.BOLD);
        view.setGravity(Gravity.CENTER);

        view.setPadding(
            dp(10), dp(6), dp(10), dp(6)
        );

        view.setBackground(round(color, 30));

        return view;
    }

    private void progress(int percent) {

        ProgressBar bar = new ProgressBar(
            this, null,
            android.R.attr.progressBarStyleHorizontal
        );

        bar.setMax(100);
        bar.setProgress(Math.max(0, Math.min(100, percent)));

        bar.setProgressTintList(
            ColorStateList.valueOf(ACCENT)
        );

        layout.addView(bar, spacing(18));
    }

    private interface ToggleAction {
        void changed(boolean checked);
    }

    private void toggle(
        String name,
        boolean enabled,
        ToggleAction action
    ) {

        Switch control = new Switch(this);

        control.setText(name);
        control.setTextSize(16);
        control.setTextColor(TEXT);
        control.setChecked(enabled);

        control.setPadding(
            dp(18), dp(18), dp(18), dp(18)
        );

        control.setBackground(round(CARD, 23));

        control.setThumbTintList(
            new ColorStateList(
                new int[][] {
                    new int[] {android.R.attr.state_checked},
                    new int[] {}
                },
                new int[] {ACCENT, Color.GRAY}
            )
        );

        control.setOnCheckedChangeListener(
            (button, checked) -> action.changed(checked)
        );

        layout.addView(control, spacing(10));
    }

    private void section(String name) {

        TextView label = text(name, 11, SECONDARY);

        label.setTypeface(null, Typeface.BOLD);
        label.setLetterSpacing(0.10f);

        label.setPadding(
            dp(8), dp(18), 0, dp(12)
        );

        layout.addView(label);
    }

    private boolean motionEnabled() {
        return animations && android.animation.ValueAnimator.areAnimatorsEnabled()
            && (!spaceMode || !spaceQuality.equals("Eco"));
    }

    private void pressMotion(View target) {
        final int quality=GraphicsProfile.quality(this);
        if(!motionEnabled() || quality==0) return;
        final float shrink=quality==4?.955f:quality==2?.975f:.99f;
        target.setOnTouchListener((v,event)-> {
            switch(event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    v.animate().cancel(); v.animate().setStartDelay(0).alpha(1f).translationY(0)
                        .scaleX(shrink).scaleY(shrink).setDuration(95).start(); break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.animate().cancel(); v.animate().setStartDelay(0).alpha(1f).translationY(0)
                        .scaleX(1f).scaleY(1f).setDuration(quality==4?290:180)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(quality==4?1.25f:.7f)).start(); break;
            }
            return false;
        });
    }

    private void hardwareFeature(String name, String feature) {

        info(name,
            getPackageManager().hasSystemFeature(feature)
            ? "Supported" : "Not detected");
    }

    private TextView text(String value, int size, int color) {

        TextView view = new TextView(this);

        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);

        return view;
    }

    private GradientDrawable round(int color, int radius) {

        GradientDrawable shape = new GradientDrawable();

        shape.setColor(color);
        if (spaceMode && color == CARD && !spaceQuality.equals("Eco")) {
            shape.setColors(new int[]{0xFF293C57,0xFF17243A});
            shape.setOrientation(GradientDrawable.Orientation.TL_BR);
            shape.setStroke(dp(1), spaceQuality.equals("Ultra") ? 0xFF57769B : 0xFF344963);
        }
        int q=GraphicsProfile.quality(this);
        if(color==CARD && q==0) shape.setColor(color);
        if(color==CARD && q!=0 && !(spaceMode && spaceQuality.equals("Eco"))) {
            boolean dark=darkMode||spaceMode;
            int hi=dark?0xFF384965:0xFFFFFFFF, lo=dark?0xFF131D30:0xFFE5EDFA;
            if(q==3){hi=dark?0xFF343A46:0xFFF5F6F8;lo=dark?0xFF20242D:0xFFE5E7EC;}
            if(q==4){hi=dark?0xFF536D98:0xFFFFFFFF;lo=dark?0xFF15233D:0xFFD4E3FA;}
            shape.setOrientation(GradientDrawable.Orientation.TL_BR);
            shape.setColors(q==2||q==4?new int[]{hi,color,lo}:new int[]{hi,lo});
            shape.setStroke(dp(1),dark?(q==4?0xFF7896C8:0xFF425470):0xFFCBD9ED);
        }
        if(color==CARD && (q==2||q==4) && !(spaceMode && spaceQuality.equals("Eco"))) {
            boolean dark=darkMode||spaceMode;
            shape.setColors(dark ? (q==4?new int[]{0xff34445d,0xff243249,0xff182234}:new int[]{0xff293449,0xff1b2535}) : new int[]{0xffffffff,0xfff5f8ff,0xffe8effa});
            shape.setStroke(dp(1),dark?0xff495b77:0xffd6e0ee);
        }
        shape.setCornerRadius(dp(radius));

        return shape;
    }

    private RippleDrawable ripple() {

        return new RippleDrawable(
            ColorStateList.valueOf(0x253978FF),
            round(CARD, 28),
            null
        );
    }

    private LinearLayout.LayoutParams spacing(int bottom) {

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(-1, -2);

        params.setMargins(0, 0, 0, dp(bottom));

        return params;
    }

    private String gb(long bytes) {

        return String.format(
            Locale.US,
            "%.2f GB",
            bytes / 1000000000.0
        );
    }

    private int dp(float value) {

        return Math.round(
            value * getResources().getDisplayMetrics().density
        );
    }

    private void toast(String message) {

        Toast.makeText(
            this, message, Toast.LENGTH_SHORT
        ).show();
    }

    private void system(String action) {

        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            toast("This Android control is unavailable");
        }
    }

    @Override
    public void onBackPressed() {

        if (currentPage.equals("Settings")) {
            super.onBackPressed();
        } else {
            goBack();
        }
    }
}
