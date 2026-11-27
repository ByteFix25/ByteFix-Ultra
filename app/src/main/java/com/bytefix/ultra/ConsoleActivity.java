package com.bytefix.ultra;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

public final class ConsoleActivity extends Activity {
    private FrameLayout frame;
    private LinearLayout panel;
    private boolean settings;
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(0xff071d56);getWindow().setNavigationBarColor(0xff071d56);show(false);}
    private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);return t;}
    private GradientDrawable tile(boolean focused){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{focused?0xff437fca:0xff17478e,0xff09265d});d.setStroke(dp(focused?2:1),focused?Color.WHITE:0xff6593c8);d.setCornerRadius(dp(3));return d;}
    private void show(boolean config){settings=config;frame=new FrameLayout(this);frame.addView(new Waves(),new FrameLayout.LayoutParams(-1,-1));
        panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(24),dp(12),dp(24),dp(12));frame.addView(panel,new FrameLayout.LayoutParams(-1,-1));
        TextView title=label(config?"Settings":"ByteFix  /  Console",28);panel.addView(title);TextView hint=label(config?"System settings  •  Select a category":"PS4 Mode (Beta, may lag)  •  Interface preview",14);panel.addView(hint);
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);LinearLayout rail=new LinearLayout(this);rail.setGravity(Gravity.CENTER_VERTICAL);scroll.addView(rail);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(config){String[] names={"Network","Sound","Display","Storage","System","Performance"};String[] pages={"Connections","Sounds and vibration","Display","Storage","About phone","Launcher performance"};String[] marks={"◎","♫","▣","▤","⚙","↗"};for(int i=0;i<names.length;i++){final String page=pages[i];card(rail,marks[i],names[i],()->{Intent in=new Intent(this,MainActivity.class);in.putExtra("console_page",page);startActivity(in);});}}
        else {card(rail,"⚙","Settings",()->show(true));card(rail,"▣","Library",()->new android.app.AlertDialog.Builder(this).setTitle("Library").setMessage("Games are not included in this beta.").setPositiveButton("OK",null).show());card(rail,"↗","ByteFix",()->startActivity(new Intent(this,MainActivity.class)));}
        TextView back=label(config?"‹  Console home":"‹  Exit console preview",16);back.setPadding(dp(10),dp(8),dp(10),dp(8));back.setFocusable(true);back.setOnClickListener(v->{if(config)show(false);else finish();});panel.addView(back);setContentView(frame);
        if(rail.getChildCount()>0)rail.getChildAt(0).requestFocus();if(GraphicsProfile.quality(this)!=0){rail.setAlpha(.35f);rail.setTranslationX(dp(35));rail.animate().alpha(1).translationX(0).setDuration(300).start();}}
    private void card(LinearLayout rail,String glyph,String name,Runnable action){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setGravity(Gravity.CENTER);c.setBackground(tile(false));c.setFocusable(true);c.setClickable(true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(132),dp(122));lp.setMargins(dp(5),dp(8),dp(5),dp(8));rail.addView(c,lp);c.addView(label(glyph,38));c.addView(label(name,17));c.setOnFocusChangeListener((v,f)->{v.setBackground(tile(f));if(GraphicsProfile.quality(this)!=0)v.animate().scaleX(f?1.06f:1).scaleY(f?1.06f:1).setDuration(150).start();});c.setOnClickListener(v->action.run());}
    @Override public void onBackPressed(){if(settings)show(false);else finish();}
    private final class Waves extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();
        Waves(){super(ConsoleActivity.this);}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();p.setShader(new LinearGradient(0,0,w,h,new int[]{0xff06143b,0xff12549b,0xff092657},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);int q=GraphicsProfile.quality(ConsoleActivity.this);double t=q==0?0:android.os.SystemClock.uptimeMillis()/2600.0;int count=q==0?1:q==4?5:3;for(int i=0;i<count;i++){path.reset();path.moveTo(0,h);for(int x=0;x<=w;x+=Math.max(4,dp(8))){float y=(float)(h*(.58+i*.055)+Math.sin(x/w*5+t+i*.8)*h*.13);path.lineTo(x,y);}path.lineTo(w,h);path.close();p.setColor(Color.argb(22+i*5,111,195,255));c.drawPath(path,p);}if(q!=0 && isShown() && hasWindowFocus())postInvalidateDelayed(Math.max(8,1000/Math.min(GraphicsProfile.cap(ConsoleActivity.this),q==3?30:q==1?60:120)));}
        @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)invalidate();}
    }
}
