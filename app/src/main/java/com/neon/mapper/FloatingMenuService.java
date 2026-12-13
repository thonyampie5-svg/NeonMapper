package com.neon.mapper;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.*;
import android.widget.*;
public class FloatingMenuService extends Service {
 WindowManager wm; TextView bubble; View panel; int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 public void onCreate(){super.onCreate();wm=(WindowManager)getSystemService(WINDOW_SERVICE);showBubble();}
 int type(){return android.os.Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;}
 GradientDrawable bg(int color,int stroke){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{color,Color.rgb(8,12,28)});d.setCornerRadius(dp(18));d.setStroke(dp(1),stroke);return d;}
 TextView button(String s,int c){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(12);t.setGravity(Gravity.CENTER);t.setPadding(dp(10),dp(8),dp(10),dp(8));t.setBackground(bg(Color.rgb(18,25,48),c));return t;}
 WindowManager.LayoutParams lp(int w,int h,int gravity){WindowManager.LayoutParams p=new WindowManager.LayoutParams(w,h,type(),WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);p.gravity=gravity;return p;}
 void showBubble(){bubble=button("N",0xff00e6ff);bubble.setTextSize(19);bubble.setTypeface(null,1);WindowManager.LayoutParams p=lp(dp(54),dp(54),Gravity.RIGHT|Gravity.CENTER_VERTICAL);p.x=dp(8);wm.addView(bubble,p);bubble.setOnClickListener(v->toggle());bubble.setOnTouchListener(new View.OnTouchListener(){float x,y;int ox,oy;public boolean onTouch(View v,android.view.MotionEvent e){if(e.getAction()==0){x=e.getRawX();y=e.getRawY();ox=p.x;oy=p.y;return false;}if(e.getAction()==2){p.x=ox+(int)(x-e.getRawX());p.y=oy+(int)(e.getRawY()-y);wm.updateViewLayout(bubble,p);return true;}return false;}});}
 void toggle(){if(panel!=null){wm.removeView(panel);panel=null;return;}LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(12),dp(12),dp(12),dp(12));box.setBackground(bg(Color.rgb(12,17,36),0xffff32aa));TextView title=button("NEON ARENA  //  QUICK HUD",0xff00e6ff);box.addView(title);add(box,"SENSITIVITY PROFILE",()->launch(1));add(box,"MACRO STUDIO",()->launch(2));add(box,"MOUSE LAB",()->launch(3));add(box,"ADVANCED TOOLS",()->launch(4));add(box,"CLOSE HUD",()->toggle());panel=box;WindowManager.LayoutParams p=lp(dp(260),-2,Gravity.RIGHT|Gravity.CENTER_VERTICAL);p.x=dp(70);wm.addView(panel,p);}
 void add(LinearLayout b,String s,Runnable r){TextView t=button(s,0xff9646ff);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(42));p.topMargin=dp(6);b.addView(t,p);t.setOnClickListener(v->r.run());}
 void launch(int tab){Intent i=new Intent(this,DashboardActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);i.putExtra("tab",tab);startActivity(i);if(panel!=null){wm.removeView(panel);panel=null;}}
 public int onStartCommand(Intent i,int f,int id){return START_STICKY;}
 public void onDestroy(){try{if(bubble!=null)wm.removeView(bubble);if(panel!=null)wm.removeView(panel);}catch(Exception ignored){}super.onDestroy();}
 public IBinder onBind(Intent i){return null;}
}