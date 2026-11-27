package com.bytefix.ultra;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.provider.Settings;
public class GlobalStatusService extends Service {
 private WindowManager wm; private View bar;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY;}
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("global_status","ByteFix global status",NotificationManager.IMPORTANCE_LOW));
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,GlobalStatusService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  if(i!=null && "stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  Notification n=new Notification.Builder(this,"global_status").setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("ByteFix status overlay active").setContentText("Separate status strip • tap Stop to remove").addAction(new Notification.Action.Builder(null,"Stop",stop).build()).setOngoing(true).build();
  startForeground(44,n);
  if(bar==null){try{
   wm=getSystemService(WindowManager.class);bar=new StatusView(this);bar.setBackgroundColor(0xFF171717);
   int height=Math.round(27*getResources().getDisplayMetrics().density);
   WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-1,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
   
lp.gravity=Gravity.TOP;
lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
lp.layoutInDisplayCutoutMode =
    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
lp.x = 0;
lp.y = 0;
lp.alpha = 0.78f;
 wm.addView(bar,lp);
  }catch(RuntimeException e){bar=null;stopSelf();}}
  return START_NOT_STICKY;
 }
 @Override public void onDestroy(){if(bar!=null&&wm!=null){try{wm.removeView(bar);}catch(Exception ignored){}}bar=null;super.onDestroy();}
 private class StatusView extends View {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 StatusView(Context c){super(c);setContentDescription("ByteFix supplementary status strip");}
 private int battery(){BatteryManager b=getSystemService(BatteryManager.class);return b==null?-1:b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);c.save();float density=getResources().getDisplayMetrics().density;density *= 1.064f; c.scale(density,density);
            float w=getWidth()/density, h=getHeight()/density, y=h/2;
            p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(14);p.setTextAlign(Paint.Align.LEFT);
            String time=android.text.format.DateFormat.getTimeFormat(getContext()).format(new java.util.Date());
            c.drawText(time,16,y-(p.ascent()+p.descent())/2,p);
            float left=16+p.measureText(time)+7;
            int level=battery();String percent=level>=0&&level<=100?String.valueOf(level):"?";
            android.os.PowerManager pm=(android.os.PowerManager)getContext().getSystemService(POWER_SERVICE);boolean saver=pm!=null&&pm.isPowerSaveMode();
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
            try{android.telephony.TelephonyManager tm=(android.telephony.TelephonyManager)getContext().getSystemService(TELEPHONY_SERVICE);android.telephony.SignalStrength ss=tm.getSignalStrength();if(ss!=null)signal=ss.getLevel();}catch(Exception ignored){}
            for(int i=0;i<4;i++){p.setColor(i<signal?Color.WHITE:0xFF555555);float x=right-15+i*4; c.drawRect(x,y+6-(4+i*3),x+2.5f,y+6,p);}
            if(signal<0){p.setColor(Color.WHITE);p.setTextSize(9);c.drawText("?",right-8,y+3,p);}
            right-=23;
            boolean wifi=false;int wifiLevel=-1;
            try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getContext().getSystemService(CONNECTIVITY_SERVICE);android.net.NetworkCapabilities nc=cm.getNetworkCapabilities(cm.getActiveNetwork());wifi=nc!=null&&nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);if(wifi){android.net.wifi.WifiManager wm=(android.net.wifi.WifiManager)getContext().getApplicationContext().getSystemService(WIFI_SERVICE);wifiLevel=android.net.wifi.WifiManager.calculateSignalLevel(wm.getConnectionInfo().getRssi(),4);}}catch(Exception ignored){}
            if(wifi){float x=right-9;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);for(int i=0;i<3;i++){float r=4+i*3;p.setColor(wifiLevel<0||i<=wifiLevel?Color.WHITE:0xFF555555);c.drawArc(x-r,y+6-r,x+r,y+6+r,225,90,false,p);}p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawCircle(x,y+5,1.3f,p);
    p.setTextSize(8);
    p.setTextAlign(Paint.Align.LEFT);
    
    right-=28;}
            c.restore();postInvalidateDelayed(1500);
        }
 }
}
