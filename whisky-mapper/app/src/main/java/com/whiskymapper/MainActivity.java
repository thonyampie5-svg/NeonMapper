package com.whiskymapper;
import android.app.*;import android.os.*;import android.graphics.Color;import android.graphics.drawable.GradientDrawable;import android.view.*;import android.widget.*;
public class MainActivity extends Activity {
 int cyan=0xff00e5ff; LinearLayout root,body;
 GradientDrawable shape(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(22);d.setStroke(1,0xff174d68);return d;}
 TextView label(String s,int z,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);return t;}
 public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(0xff060b14);getWindow().setNavigationBarColor(0xff060b14);home();}
 void home(){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,18,24,14);root.setBackgroundColor(0xff060b14);setContentView(root);
 LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);root.addView(head,new LinearLayout.LayoutParams(-1,70));
 head.addView(label("⬡",42,cyan));LinearLayout brand=new LinearLayout(this);brand.setPadding(12,0,0,0);brand.setOrientation(1);head.addView(brand);brand.addView(label("WHISKY MAPPER",23,-1));brand.addView(label("CYBER CONTROL SYSTEM  •  ANDROID",10,cyan));
 body=new LinearLayout(this);body.setOrientation(1);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
 card("WELCOME BACK","Tu centro de control gaming. Interfaz horizontal inspirada en PS5 Pro y RedMagic.");
 LinearLayout row=new LinearLayout(this);body.addView(row);button(row,"MAPPER",()->mapper());button(row,"GAME SPACE",()->games());button(row,"DISPLAY LAB",()->display());
 card("GALAXY A16 4G  •  4 GB RAM","Perfil ligero · Android · Sin root");
 }
 void card(String h,String s){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(20,18,20,18);c.setBackground(shape(0xff0d1929));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=14;body.addView(c,p);c.addView(label(h,17,cyan));TextView d=label(s,12,0xffc5d4e0);d.setPadding(0,9,0,0);c.addView(d);}
 void button(LinearLayout r,String s,Runnable a){Button b=new Button(this);b.setText(s);b.setTextColor(-1);b.setTextSize(10);b.setBackground(shape(0xff07516b));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,60,1);p.setMargins(3,6,3,6);r.addView(b,p);b.setOnClickListener(v->a.run());}
 void page(String title,String desc){body.removeAllViews();card(title,desc);Button back=new Button(this);back.setText("VOLVER AL INICIO");body.addView(back);back.setOnClickListener(v->home());}
 void mapper(){page("TACTICAL MAPPER","Editor visual inicial: configura zonas y controles táctiles. El mapeo efectivo requiere permisos y compatibilidad del juego.");}
 void games(){page("GAME SPACE","Biblioteca y perfiles de juegos. Añade Free Fire y configura un perfil por juego.");}
 void display(){page("DISPLAY LAB","Saturación, nitidez, tinte, contraste, brillo, gamma y temperatura de color. Los controles visuales son presets internos; no alteran globalmente la pantalla.");}
}
