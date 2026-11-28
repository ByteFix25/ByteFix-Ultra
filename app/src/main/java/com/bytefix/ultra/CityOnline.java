package com.bytefix.ultra;
import java.net.*;import java.io.*;import android.graphics.*;import android.view.*;import org.json.*;import java.util.concurrent.*;
final class CityOnline extends View {
 final ConsoleActivity a; final Paint p=new Paint(3); final String endpoint,pin,token; final int slot; final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(); volatile float dx,dy; volatile JSONObject state; volatile String status="Connecting"; volatile boolean closed; float[] xs={.05f,.15f},ys={.05f,.05f},angles={0,0}; boolean initialized; float cx,cy,zoom=1.2f,joyX,joyY; int pointer=-1; long last; static final int N=20; static final float CELL=320, WORLD=6400,ROAD=112; int quality=1; int inputMode; final boolean[] keys=new boolean[4]; int vehicle=0; final float[] trailX=new float[220],trailY=new float[220]; int trailHead=0,trailCount=0; long trailTime; final float[] patrolX=new float[6],patrolY=new float[6],patrolAngle=new float[6]; final boolean[] patrolVisible=new boolean[6]; long introStart; volatile boolean restart, snack, challenge; int engineStream,sirenStream,engineSound,sirenSound; android.media.SoundPool sounds; volatile boolean engineReady,sirenReady; long soundUpdate;
 CityOnline(ConsoleActivity a,String url,String pin,String token,int slot){super(a);this.a=a;endpoint=url;this.pin=pin;this.token=token;this.slot=slot;setFocusableInTouchMode(true);inputMode=a.getSharedPreferences("console52",0).getInt("input513",0);quality=a.getSharedPreferences("city511",0).getInt("quality",1);vehicle=a.getSharedPreferences("city511",0).getInt("vehicle",0);initSounds();}
  static JSONObject request(String url,String route,JSONObject data)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(url+route).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(3500);c.setReadTimeout(3500);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try{try(OutputStream out=c.getOutputStream()){out.write(data.toString().getBytes("UTF-8"));}int code=c.getResponseCode();InputStream in=code==200?c.getInputStream():c.getErrorStream();if(in==null)throw new IOException("Server returned "+code);ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream stream=in){byte[] buf=new byte[1024];int n;while((n=stream.read(buf))!=-1){if(b.size()+n>8192)throw new IOException("Response too large");b.write(buf,0,n);}}JSONObject result=new JSONObject(b.toString("UTF-8"));if(code!=200)throw new IOException(result.optString("error","Server error"));return result;}finally{c.disconnect();}}

 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();requestFocus();worker.scheduleWithFixedDelay(()->{if(closed||!hasWindowFocus())return;try{JSONObject q=new JSONObject();q.put("pin",pin);q.put("token",token);q.put("dx",dx);q.put("dy",dy);if(restart){q.put("restart",true);restart=false;}if(snack){q.put("snack",true);snack=false;}if(challenge){q.put("challenge",true);challenge=false;}JSONObject next=request(endpoint,"/state",q);if(next.optInt("protocol")!=3)throw new java.io.IOException("Update laptop server");state=next;status="Connected";}catch(Exception e){status="Offline / "+e.getMessage();}},0,50,TimeUnit.MILLISECONDS);}
 @Override protected void onDetachedFromWindow(){closed=true;worker.shutdownNow();for(Bitmap b:tiles.values())b.recycle();tiles.clear();if(sounds!=null){sounds.release();sounds=null;}super.onDetachedFromWindow();}
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus){dx=dy=0;pointer=-1;java.util.Arrays.fill(keys,false);if(sounds!=null)sounds.autoPause();}else if(sounds!=null)sounds.autoResume();}
 void rect(Canvas c,int color,float x,float y,float w,float h){p.setColor(color);c.drawRect(x,y,x+w,y+h,p);}void circle(Canvas c,int color,float x,float y,float r){p.setColor(color);c.drawCircle(x,y,r,p);}void label(Canvas c,String s,float x,float y,float size){p.setColor(-1);p.setTextSize(size);c.drawText(s,x,y,p);}float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
 void drawTree(Canvas c,float x,float y,int seed){
  java.util.Random r=new java.util.Random(seed);
  float radius=14+r.nextFloat()*5;
  int[] foliage={0xff294b2d,0xff355c35,0xff416b3b,0xff527d43,0xff658e4d,0xff789b58};
  p.setColor(0x43303b26);c.drawOval(x-radius+7,y-radius+9,x+radius+10,y+radius+13,p);
  p.setColor(0xff68513a);c.drawCircle(x,y+4,3,p);
  // Irregular overlapping crown lobes, with upper-left illumination.
  for(int i=0;i<17;i++){
   double a=i*2.399963;float d=radius*.78f*(float)Math.sqrt(r.nextFloat());
   float lx=x+(float)Math.cos(a)*d,ly=y+(float)Math.sin(a)*d;
   float rr=radius*(.28f+r.nextFloat()*.24f);
   circle(c,foliage[0],lx,ly,rr+1.4f);
  }
  for(int i=0;i<38;i++){
   double a=i*2.399963;float d=radius*.79f*(float)Math.sqrt(r.nextFloat());
   float lx=x+(float)Math.cos(a)*d,ly=y+(float)Math.sin(a)*d;
   float rr=radius*(.14f+r.nextFloat()*.20f);
   int shade=Math.max(1,Math.min(5,3+(int)((x-lx+y-ly)/radius*1.6f)+r.nextInt(3)-1));
   circle(c,foliage[shade],lx,ly,rr);
  }
  for(int i=0;i<48;i++){
   double a=r.nextDouble()*Math.PI*2;float d=radius*.78f*(float)Math.sqrt(r.nextFloat());
   float lx=x+(float)Math.cos(a)*d,ly=y+(float)Math.sin(a)*d;
   circle(c,foliage[2+r.nextInt(4)],lx,ly,.6f+r.nextFloat()*1.1f);
  }
 }
   void drawCityGeometry(Canvas c,float left,float top,float right,float bottom){
  c.drawColor(0xff494652);
  int i0=Math.max(0,(int)(left/CELL)-1),j0=Math.max(0,(int)(top/CELL)-1),i1=Math.min(N-1,(int)(right/CELL)+1),j1=Math.min(N-1,(int)(bottom/CELL)+1);
  for(int i=i0;i<=i1;i++)for(int j=j0;j<=j1;j++){
   float x=i*CELL,y=j*CELL;int seed=i*7919+j*3571;java.util.Random r=new java.util.Random(seed);
   rect(c,0xff393640,x,y,ROAD,CELL);rect(c,0xff393640,x,y,CELL,ROAD);if(quality>0){for(int k=0;k<70;k++){float xx=r.nextFloat()*CELL, yy=r.nextFloat()*ROAD;rect(c,0x285d5860,x+xx,y+yy,3,2);}}
   rect(c,0xff4d4954,x+9,y+ROAD,ROAD-18,CELL-ROAD);rect(c,0xff4d4954,x+ROAD,y+9,CELL-ROAD,ROAD-18);
   rect(c,0xffaaa69a,x+ROAD,y+ROAD,CELL-ROAD,CELL-ROAD);
   rect(c,0xff69665d,x+ROAD,y+ROAD,CELL-ROAD,3);rect(c,0xffd1c9b6,x+ROAD+3,y+ROAD+3,CELL-ROAD-6,3);
   if(quality>0){for(int k=0;k<13;k++){rect(c,0x22706c64,x+ROAD+k*16,y+ROAD,1,CELL-ROAD);rect(c,0x22706c64,x+ROAD,y+ROAD+k*16,CELL-ROAD,1);}}
   float bx=x+ROAD+18,by=y+ROAD+18;
   if(Math.floorMod(seed,9)==0){rect(c,0xff526846,bx,by,172,172);rect(c,0xffb3aa90,bx+78,by,13,172);rect(c,0xffb3aa90,bx,by+78,172,13);for(int t=0;t<4;t++)drawTree(c,bx+30+(t%2)*110,by+30+(t/2)*110,seed+t);}
   else if(Math.floorMod(seed,9)==1){rect(c,0xff67656a,bx,by,172,172);for(int k=0;k<5;k++){rect(c,0xffc7bfaa,bx+12+k*30,by+10,2,48);rect(c,0xffc7bfaa,bx+12+k*30,by+114,2,48);}}
   else {int kind=Math.floorMod(seed,7);if(kind==0){roofRetro(c,bx,by,79,170,seed);roofRetro(c,bx+92,by,80,170,seed+1);}else if(kind==1){roofRetro(c,bx,by,172,76,seed);roofRetro(c,bx,by+92,172,80,seed+1);}else if(kind==2){roofRetro(c,bx,by,72,72,seed);roofRetro(c,bx+94,by,78,72,seed+2);roofRetro(c,bx,by+94,172,78,seed+3);}else if(kind==3){roofRetro(c,bx,by,172,58,seed);roofRetro(c,bx,by+72,65,100,seed+1);roofRetro(c,bx+84,by+72,88,100,seed+2);}else if(kind==4){roofRetro(c,bx+18,by+16,136,140,seed);}else{roofRetro(c,bx,by,172,172,seed);}}
   for(int t=0;t<4;t++){rect(c,0xffc7a85d,x+ROAD/2-2,y+ROAD+12+t*48,3,22);rect(c,0xffc7a85d,x+ROAD+12+t*48,y+ROAD/2-2,22,3);}
   rect(c,0xffbcb9ad,x+8,y+ROAD,2,CELL-ROAD);rect(c,0xffbcb9ad,x+ROAD-10,y+ROAD,2,CELL-ROAD);rect(c,0xffbcb9ad,x+ROAD,y+8,CELL-ROAD,2);rect(c,0xffbcb9ad,x+ROAD,y+ROAD-10,CELL-ROAD,2);
   for(int t=0;t<7;t++){rect(c,0xffc8c2b7,x+10+t*14,y+ROAD-14,8,4);rect(c,0xffc8c2b7,x+ROAD-14,y+10+t*14,4,8);}
   if(quality>0)for(int k=0;k<50;k++){float a=r.nextFloat()*ROAD,b=r.nextFloat()*CELL;rect(c,0x18302c34,x+a,y+b,2,1);}
  }
 }
 void roofRetro(Canvas c,float x,float y,float w,float h,int seed){
  java.util.Random r=new java.util.Random(seed);int[] colors={0xff87776a,0xffaa9179,0xff7e8583,0xff9b6e59,0xffb1a48b,0xff777781};int col=colors[r.nextInt(colors.length)];
  rect(c,0x55302b30,x+12,y+16,w,h);rect(c,0xff49413d,x+3,y+5,w+5,h+8);if(quality>0){for(int k=6;k<w-4;k+=13)rect(c,0xff83796d,x+k,y+h+2,7,7);}rect(c,0xff514b49,x+4,y+4,w,h);rect(c,col,x,y,w,h);rect(c,0xffc1b5a2,x,y,w,3);rect(c,0xffc1b5a2,x,y,3,h);rect(c,0xff4d4845,x+w-4,y,4,h);rect(c,0xff4d4845,x,y+h-4,w,4);
  if(quality>0){for(int k=8;k<h-5;k+=8)rect(c,0x22504942,x+5,y+k,w-10,1);for(int k=0;k<(quality==2?110:30);k++){float xx=x+5+r.nextFloat()*(w-10),yy=y+5+r.nextFloat()*(h-10);rect(c,k%2==0?0x24736d64:0x24e0d3b9,xx,yy,2+r.nextFloat()*3,1);}}
  float ax=x+w*.23f,ay=y+h*.25f;rect(c,0x66333333,ax+4,ay+4,25,20);rect(c,0xff9da4a1,ax,ay,25,20);for(int k=0;k<4;k++)rect(c,0xff515c5c,ax+3,ay+3+k*4,19,2);
  if(w>100){rect(c,0xff504f51,x+w-42,y+h-40,24,24);rect(c,0xffb3a691,x+w-40,y+h-38,20,20);}
  if(quality==2){for(int k=12;k<w-8;k+=17)rect(c,0xff424e53,x+k,y+h-6,10,3);}
 }
final java.util.LinkedHashMap<Integer,Bitmap> tiles=new java.util.LinkedHashMap<>(16,.75f,true);
 final Paint mapPaint=new Paint(0); final RectF dest=new RectF();
 void city(Canvas c,float left,float top,float right,float bottom){
  int tile=640;int x0=Math.max(0,(int)Math.floor(left/tile)),y0=Math.max(0,(int)Math.floor(top/tile));int x1=Math.min(9,(int)Math.floor(right/tile)),y1=Math.min(9,(int)Math.floor(bottom/tile));
  for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){int key=y*10+x;Bitmap b=tiles.get(key);if(b==null){try{int res=quality==0?240:quality==1?400:640;b=Bitmap.createBitmap(res,res,Bitmap.Config.RGB_565);Canvas tc=new Canvas(b);tc.scale(res/640f,res/640f);tc.translate(-x*tile,-y*tile);drawCityGeometry(tc,x*tile,y*tile,(x+1)*tile,(y+1)*tile);tiles.put(key,b);}catch(OutOfMemoryError err){c.save();c.clipRect(x*tile,y*tile,(x+1)*tile,(y+1)*tile);drawCityGeometry(c,left,top,right,bottom);c.restore();continue;}}
   dest.set(x*tile,y*tile,(x+1)*tile,(y+1)*tile);c.drawBitmap(b,null,dest,mapPaint);
  }while(tiles.size()>(quality==0?6:12)){Integer k=tiles.keySet().iterator().next();tiles.remove(k);}
 }
 void initSounds(){try{sounds=new android.media.SoundPool.Builder().setMaxStreams(2).setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME).build()).build();sounds.setOnLoadCompleteListener((sp,id,status)->{if(status==0){if(id==engineSound)engineReady=true;if(id==sirenSound)sirenReady=true;}});engineSound=sounds.load(a, R.raw.city_engine_loop,1);sirenSound=sounds.load(a,R.raw.city_alert_loop,1);}catch(Exception ignored){}}
 void audio(float speed,int stars){if(sounds==null||!hasWindowFocus())return;long now=android.os.SystemClock.uptimeMillis();if(now-soundUpdate<100)return;soundUpdate=now;float rate=.65f+1.15f*clamp(speed/240,0,1);if(engineReady){if(engineStream==0)engineStream=sounds.play(engineSound,.12f,.12f,1,-1,rate);else sounds.setRate(engineStream,rate);}if(sirenReady){if(stars>0&&sirenStream==0)sirenStream=sounds.play(sirenSound,.17f,.17f,1,-1,1);if(stars==0&&sirenStream!=0){sounds.stop(sirenStream);sirenStream=0;}}}
 void cars(){dx=dy=0;pointer=-1;new android.app.AlertDialog.Builder(a).setTitle("Garage / choose your car").setSingleChoiceItems(new String[]{"Compact / blue","Sport / red","Taxi / yellow","Van / cream","Classic / green"},vehicle,(d,k)->{vehicle=k;a.getSharedPreferences("city511",0).edit().putInt("vehicle",k).apply();d.dismiss();}).setNegativeButton("Back",null).show();}
 int vehicleColor(){return new int[]{0xff3979c9,0xffc83b36,0xffd7b735,0xffd8d1b7,0xff508c65}[Math.max(0,Math.min(4,vehicle))];}
 void patrol(Canvas c,int alert,long now){
  if(!initialized)return;
  if(alert==0){java.util.Arrays.fill(patrolVisible,false);}
  long ms=android.os.SystemClock.uptimeMillis();
  if(ms-trailTime>=100){trailTime=ms;trailX[trailHead]=xs[slot];trailY[trailHead]=ys[slot];trailHead=(trailHead+1)%trailX.length;trailCount=Math.min(trailCount+1,trailX.length);}
  for(int k=0;k<alert*2;k++){int lag=12+k*8;if(trailCount<=lag+1)continue;int i=(trailHead-1-lag+trailX.length)%trailX.length,j=(i+1)%trailX.length;float px=trailX[i],py=trailY[i];float angle=(float)Math.toDegrees(Math.atan2(trailY[j]-py,trailX[j]-px));
   if(Math.hypot(px-xs[slot],py-ys[slot])>=48){patrolX[k]=px;patrolY[k]=py;patrolAngle[k]=angle;patrolVisible[k]=true;}
   else if(patrolVisible[k]){px=patrolX[k];py=patrolY[k];angle=patrolAngle[k];}
   else continue;car(c,px,py,angle,0xffe5e5e5);c.save();c.translate(px,py);c.rotate(angle);rect(c,(now/350000000L+k)%2==0?0xffef3449:0xff326dff,-5,-8,10,16);c.restore();}
 }
 void menu(){dx=dy=0;pointer=-1;java.util.Arrays.fill(keys,false);new android.app.AlertDialog.Builder(a).setTitle("GTA1-inspired / Paused").setItems(new String[]{"Restart my run","Snacks / restore energy","Performance","Start patrol challenge","Cars / garage","Input device","Exit to Home"},(d,i)->{if(i==0)restart=true;else if(i==1)snack=true;else if(i==2)new android.app.AlertDialog.Builder(a).setTitle("Performance").setSingleChoiceItems(new String[]{"Eco / older devices / 25 FPS","High / display cadence","Ultra / display cadence"},quality,(dd,k)->{quality=k;tiles.clear();a.getSharedPreferences("city511",0).edit().putInt("quality",k).apply();dd.dismiss();}).setNegativeButton("Back",null).show();else if(i==3)challenge=true;else if(i==4)cars();else if(i==5)new android.app.AlertDialog.Builder(a).setTitle("Input device").setSingleChoiceItems(new String[]{"Phone","Controller","Keyboard"},inputMode,(dd,k)->{inputMode=k;a.getSharedPreferences("console52",0).edit().putInt("input513",k).apply();java.util.Arrays.fill(keys,false);dx=dy=0;dd.dismiss();requestFocus();}).setNegativeButton("Back",null).show();else a.show("home");}).setNegativeButton("Resume",null).show();}
 boolean road(float x,float y){return x>=24&&x<=WORLD-24&&y>=24&&y<=WORLD-24&&((x%CELL>=24&&x%CELL<=88)||(y%CELL>=24&&y%CELL<=88));}
 void car(Canvas c,float x,float y,float angle,int color){c.save();c.translate(x,y);c.rotate(angle);rect(c,0x77000000,-19,-8,42,22);rect(c,0xff171b1e,-14,-13,9,4);rect(c,0xff171b1e,8,-13,9,4);rect(c,0xff171b1e,-14,9,9,4);rect(c,0xff171b1e,8,9,9,4);p.setColor(color);c.drawRoundRect(-21,-10,21,10,5,5,p);rect(c,0x66000000,-18,7,36,2);rect(c,0x55ffffff,-16,-9,31,2);rect(c,0x33000000,12,-7,5,14);rect(c,0x44ffffff,-7,-6,8,12);if(quality==2){rect(c,0x446f7779,-18,-9,35,2);rect(c,0xff1d252b,-2,-10,2,20);}
 rect(c,0xff293b45,3,-8,8,16);rect(c,0xff293b45,-13,-8,5,16);rect(c,0xffe7e2b4,17,-8,3,4);rect(c,0xffe7e2b4,17,4,3,4);rect(c,0xffb53e37,-21,-8,3,4);rect(c,0xffb53e37,-21,4,3,4);c.restore();}
 @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;long now=System.nanoTime();
 if(introStart==0)introStart=now;
 if(now-introStart<6500000000L){dx=dy=0;c.drawColor(0xff101820);float u=Math.min(w/960f,h/540f);c.save();c.translate(w/2,h/2);c.scale(u,u);p.setTextAlign(Paint.Align.CENTER);
 boolean first=now-introStart<3300000000L;
 label(c,first?"CONTENT NOTICE":"INDEPENDENT FAN PROJECT",0,-105,35);
 label(c,first?"Arcade driving, flashing patrol lights and sirens.":"Inspired by the original Grand Theft Auto (1997).",0,-35,22);
 label(c,first?"Younger players: ask a parent or guardian before playing.":"ByteFix does not own Grand Theft Auto.",0,5,20);
 label(c,first?"Not an officially rated game.":"Not affiliated with or endorsed by Rockstar Games.",0,45,20);
 rect(c,0xff34424c,-180,110,360,6);rect(c,0xff75b8dc,-180,110,360*clamp((now-introStart)/6500000000f,0,1),6);
 label(c,"Preparing city",0,145,18);p.setTextAlign(Paint.Align.LEFT);c.restore();postInvalidateDelayed(40);return;}
 float dt=last==0?.016f:clamp((now-last)/1e9f,.001f,.05f);last=now;float alpha=1-(float)Math.exp(-dt*14);JSONObject s=state;JSONArray players=s==null?null:s.optJSONArray("players");int count=players==null?0:Math.min(2,players.length());float speed=0;for(int i=0;i<count;i++){JSONObject v=players.optJSONObject(i);if(v==null)continue;float x=(float)v.optDouble("x")*WORLD,y=(float)v.optDouble("y")*WORLD,ang=(float)v.optDouble("angle",0);if(!initialized||Math.abs(xs[i]-x)>150||Math.abs(ys[i]-y)>150){xs[i]=x;ys[i]=y;angles[i]=ang;}else{float nx=xs[i]+(x-xs[i])*alpha,ny=ys[i]+(y-ys[i])*alpha;if(road(nx,ys[i]))xs[i]=nx;if(road(xs[i],ny))ys[i]=ny;if(!road(xs[i],ys[i])){xs[i]=x;ys[i]=y;}angles[i]+=(((ang-angles[i]+540)%360)-180)*alpha;}if(i==slot)speed=(float)v.optDouble("speed",0);}if(count>slot){if(!initialized){cx=xs[slot];cy=ys[slot];}initialized=true;cx+=(xs[slot]-cx)*alpha;cy+=(ys[slot]-cy)*alpha;}float targetZoom=(quality==0?2.65f:2.05f)-.10f*clamp(speed/240,0,1);zoom+=(targetZoom-zoom)*(1-(float)Math.exp(-dt*3));float scale=zoom*Math.min(w/960,h/540);float vw=w/scale,vh=h/scale;float lead=clamp(speed/240,0,1)*48;float heading=(float)Math.toRadians(angles[slot]);float camX=clamp(cx+(float)Math.cos(heading)*lead,vw/2,Math.max(vw/2,WORLD-vw/2)),camY=clamp(cy+(float)Math.sin(heading)*lead,vh/2,Math.max(vh/2,WORLD-vh/2));c.drawColor(0xff353c3e);c.save();c.translate(w/2,h/2);c.scale(scale,scale);c.translate(-camX,-camY);city(c,camX-vw/2,camY-vh/2,camX+vw/2,camY+vh/2);if(s!=null){JSONArray t=s.optJSONArray("target");if(t!=null){float x=(float)t.optDouble(0)*WORLD,y=(float)t.optDouble(1)*WORLD;circle(c,0x77ffda53,x,y,25);circle(c,0xffffd35a,x,y,10);}}int alert=count>slot?players.optJSONObject(slot).optInt("stars"):0;patrol(c,alert,now);if(alert==3){circle(c,0x33fff6ab,xs[slot],ys[slot],85);circle(c,0x66566267,xs[slot]+65,ys[slot]-65,21);rect(c,0xffabb3b7,xs[slot]+30,ys[slot]-68,70,5);}for(int i=0;i<count;i++)car(c,xs[i],ys[i],angles[i],i==slot?vehicleColor():0xffe67b45);c.restore();JSONObject self=count>slot?players.optJSONObject(slot):null;int stars=self==null?0:self.optInt("stars");int energy=self==null?100:self.optInt("energy",100);audio(speed,stars);if(stars>0){boolean red=(now/650000000L)%2==0;rect(c,red?0x22ff293d:0x223b75ff,0,0,w,h);}float ui=Math.min(w/960,h/540);c.save();c.scale(ui,ui);float sw=w/ui,sh=h/ui;rect(c,0xc0192228,12,12,330,80);label(c,"GTA1-INSPIRED   /   "+pin,24,37,20);label(c,status,24,60,15);label(c,"Deliveries: "+(count>slot?players.optJSONObject(slot).optInt("score"):0)+"   Players: "+count+"/2",24,80,15);if(inputMode==0){float jx=136,jy=sh-137;circle(c,0x99313e45,jx,jy,106);circle(c,0x556c8b95,jx,jy,82);circle(c,0xddd3e1e5,jx+dx*73,jy+dy*73,39);label(c,"STEER",jx-25,jy+125,16);}else label(c,inputMode==2?"WASD / ARROWS":"LEFT STICK",24,sh-30,19);rect(c,0xc0192228,sw/2-100,sh-93,200,70);label(c,Math.round(speed*.5f)+" km/h",sw/2-65,sh-53,30);rect(c,0xff323a3e,sw/2-87,sh-40,174,7);rect(c,0xff50d4a1,sw/2-87,sh-40,174*clamp(speed/240,0,1),7);rect(c,0xc0192228,sw/2-65,12,130,46);label(c,"MENU",sw/2-32,42,21);rect(c,0xff343b40,24,94,160,12);rect(c,0xff61d89e,24,94,160*energy/100f,12);label(c,"ENERGY "+energy,24,125,15);label(c,(stars>=1?"★":"☆")+(stars>=2?"★":"☆")+(stars>=3?"★":"☆"),24,154,26);if(stars>0)label(c,stars==3?"AIR SUPPORT / spotlight":stars==2?"PATROL ALERT II":"PATROL ALERT I",24,178,14);float mx=sw-132,my=14;rect(c,0xc0192228,mx,my,118,118);for(int i=0;i<N;i++){rect(c,0xff777d7d,mx+3+i*110f/N,my+3,2,110);rect(c,0xff777d7d,mx+3,my+3+i*110f/N,110,2);}if(s!=null){JSONArray t=s.optJSONArray("target");if(t!=null)circle(c,0xffffd35a,mx+3+(float)t.optDouble(0)*110,my+3+(float)t.optDouble(1)*110,3);}for(int i=0;i<count;i++)circle(c,i==slot?0xff54b9e8:0xffe67b45,mx+3+xs[i]/WORLD*110,my+3+ys[i]/WORLD*110,3);c.restore();if(!closed){if(quality==0)postInvalidateDelayed(40);else postInvalidateOnAnimation();}}
 void steer(float x,float y){float u=Math.min(getWidth()/960f,getHeight()/540f);float xx=x/u-136,yy=y/u-(getHeight()/u-137),r=(float)Math.hypot(xx,yy);if(r<8){dx=dy=0;}else{float div=Math.max(73,r);dx=xx/div;dy=yy/div;}}
 @Override public boolean onTouchEvent(MotionEvent e){if(introStart==0||System.nanoTime()-introStart<6500000000L)return true;int action=e.getActionMasked(),index=e.getActionIndex();if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){float u=Math.min(getWidth()/960f,getHeight()/540f);if(e.getY(index)/u<62&&Math.abs(e.getX(index)/u-getWidth()/u/2)<70){menu();return true;}if(inputMode==0&&pointer<0&&Math.hypot(e.getX(index)/u-136,e.getY(index)/u-(getHeight()/u-137))<125){pointer=e.getPointerId(index);steer(e.getX(index),e.getY(index));}}else if(action==MotionEvent.ACTION_MOVE){int i=e.findPointerIndex(pointer);if(i>=0)steer(e.getX(i),e.getY(i));}else if(action==MotionEvent.ACTION_CANCEL||((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)&&e.getPointerId(index)==pointer)){pointer=-1;dx=dy=0;}return true;}
 @Override public boolean onGenericMotionEvent(MotionEvent e){if(inputMode==1&&(e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&e.getAction()==MotionEvent.ACTION_MOVE){float x=e.getAxisValue(MotionEvent.AXIS_X),y=e.getAxisValue(MotionEvent.AXIS_Y);dx=Math.abs(x)>.12f?x:0;dy=Math.abs(y)>.12f?y:0;return true;}return super.onGenericMotionEvent(e);}
 int direction(int key){switch(key){case KeyEvent.KEYCODE_W:case KeyEvent.KEYCODE_DPAD_UP:return 0;case KeyEvent.KEYCODE_S:case KeyEvent.KEYCODE_DPAD_DOWN:return 1;case KeyEvent.KEYCODE_A:case KeyEvent.KEYCODE_DPAD_LEFT:return 2;case KeyEvent.KEYCODE_D:case KeyEvent.KEYCODE_DPAD_RIGHT:return 3;default:return -1;}}
 void keyVector(){dx=(keys[3]?1:0)-(keys[2]?1:0);dy=(keys[1]?1:0)-(keys[0]?1:0);}
 @Override public boolean onKeyDown(int key,KeyEvent e){if(key==KeyEvent.KEYCODE_ESCAPE||key==KeyEvent.KEYCODE_BUTTON_START){if(e.getRepeatCount()==0)menu();return true;}int i=direction(key);if(inputMode!=0&&i>=0){keys[i]=true;keyVector();return true;}return super.onKeyDown(key,e);}
 @Override public boolean onKeyUp(int key,KeyEvent e){int i=direction(key);if(inputMode!=0&&i>=0){keys[i]=false;keyVector();return true;}return super.onKeyUp(key,e);}
}
