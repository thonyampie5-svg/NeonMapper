package com.neon.mapper;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class DashboardActivity extends Activity {
    static final int BG=Color.rgb(5,8,19), PANEL=Color.rgb(15,22,39), CYAN=Color.rgb(0,230,255), PURPLE=Color.rgb(150,70,255), PINK=Color.rgb(255,50,170);
    SharedPreferences prefs; LinearLayout content, nav; TextView status; int selected=0;
    String[] tabs={"CENTRO","SENSIBILIDAD","MACROS","MOUSE & DPI","HERRAMIENTAS"};
    @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("neon",0);setRequestedOrientation(0);build();show(getIntent().getIntExtra("tab",0));}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);show(i.getIntExtra("tab",0));}\n    int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable shape(int color,int stroke){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{color,Color.rgb(11,16,32)});d.setCornerRadius(dp(18));d.setStroke(dp(1),stroke);return d;}
    TextView txt(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void build(){
        LinearLayout root=col();root.setBackgroundColor(BG);root.setPadding(dp(12),dp(10),dp(12),dp(10));
        LinearLayout header=row();header.setPadding(dp(8),dp(4),dp(8),dp(10));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.neon_logo);header.addView(logo,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout brand=col();TextView name=txt("NEON//ARENA",22,CYAN);name.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);name.setShadowLayer(15,0,0,CYAN);brand.addView(name);brand.addView(txt("CONSOLE EDITION  •  ANDROID GAMING HUB",9,Color.LTGRAY));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.leftMargin=dp(10);header.addView(brand,bp);
        status=txt("SYSTEM READY  •  "+Build.MODEL,10,Color.rgb(135,240,220));header.addView(status);root.addView(header);
        View line=new View(this);line.setBackgroundColor(Color.rgb(38,72,100));root.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
        LinearLayout body=row();body.setGravity(Gravity.TOP);body.setPadding(0,dp(10),0,0);
        nav=col();nav.setPadding(0,dp(4),dp(10),0);body.addView(nav,new LinearLayout.LayoutParams(dp(160),-1));
        ScrollView sc=new ScrollView(this);content=col();content.setPadding(dp(8),dp(4),dp(8),dp(20));sc.addView(content);body.addView(sc,new LinearLayout.LayoutParams(0,-1,1));root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        TextView foot=txt("NEON ARENA  /  PLAY SMART  /  BUILD 3.1",9,Color.GRAY);foot.setGravity(Gravity.RIGHT);root.addView(foot);
        setContentView(root);
        for(int i=0;i<tabs.length;i++){final int k=i;TextView b=txt(tabs[i],11,Color.WHITE);b.setGravity(Gravity.CENTER_VERTICAL);b.setPadding(dp(12),0,0,0);b.setBackground(shape(Color.rgb(15,22,39),i==0?CYAN:Color.rgb(45,57,78)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.bottomMargin=dp(8);nav.addView(b,p);b.setOnClickListener(v->show(k));}
        TextView overlay=txt("◉  FLOATING HUD",11,PINK);overlay.setGravity(Gravity.CENTER);overlay.setBackground(shape(Color.rgb(32,14,38),PINK));nav.addView(overlay,new LinearLayout.LayoutParams(-1,dp(46)));overlay.setOnClickListener(v->enableOverlay());
    }
    void show(int n){selected=n;content.removeAllViews();for(int i=0;i<nav.getChildCount()&&i<tabs.length;i++)nav.getChildAt(i).setBackground(shape(Color.rgb(15,22,39),i==n?CYAN:Color.rgb(45,57,78)));
        if(n==0)home();if(n==1)sensitivity();if(n==2)macros();if(n==3)mouse();if(n==4)tools();}
    void heading(String title,String sub){TextView h=txt(title,22,Color.WHITE);h.setTypeface(null,Typeface.BOLD);h.setShadowLayer(12,0,0,PURPLE);content.addView(h);TextView s=txt(sub,11,Color.LTGRAY);s.setPadding(0,dp(5),0,dp(14));content.addView(s);}
    LinearLayout card(String title,String desc){LinearLayout c=col();c.setPadding(dp(14),dp(12),dp(14),dp(12));c.setBackground(shape(PANEL,CYAN));TextView h=txt(title,14,CYAN);h.setTypeface(null,Typeface.BOLD);c.addView(h);TextView d=txt(desc,11,Color.rgb(190,204,224));d.setPadding(0,dp(5),0,0);c.addView(d);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(10);content.addView(c,p);return c;}
    void button(LinearLayout parent,String title,int color,Runnable action){TextView b=txt(title,11,Color.WHITE);b.setGravity(Gravity.CENTER);b.setPadding(dp(12),0,dp(12),0);b.setBackground(shape(Color.rgb(24,28,48),color));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(42));p.topMargin=dp(8);parent.addView(b,p);b.setOnClickListener(v->action.run());}
    void home(){heading("COMMAND CENTER","Tu espacio gaming. Acceso rápido, perfiles y herramientas en horizontal.");
        LinearLayout c=card("FREE FIRE  •  GAME PROFILE","Perfil local para Free Fire. Los valores se guardan en el dispositivo y se aplican manualmente dentro del juego.");
        button(c,"ABRIR SENSIBILIDAD  →",CYAN,()->show(1));button(c,"ABRIR MACRO STUDIO  →",PINK,()->show(2));
        LinearLayout tools=card("QUICK TOOLS","Herramientas rápidas para preparar la sesión.");
        button(tools,"ACTIVAR FLOATING HUD",PURPLE,()->enableOverlay());button(tools,"MONITOR DEL DISPOSITIVO",CYAN,()->show(4));
        card("HARDWARE","Modelo: "+Build.MODEL+"\nAndroid: "+Build.VERSION.RELEASE+"\nPantalla: "+getResources().getDisplayMetrics().widthPixels+" × "+getResources().getDisplayMetrics().heightPixels+" px");
    }
    void sensitivity(){heading("AIM & SENSITIVITY","Perfiles personalizables. No modifican directamente los archivos de Free Fire.");
        String[] names={"General","Punto rojo","Mira 2x","Mira 4x","Francotirador","Vista libre","Botón de disparo"};int[] defs={95,90,85,80,50,75,48};
        Spinner preset=new Spinner(this);String[] modes={"PERSONALIZADO","PRECISIÓN","EQUILIBRADO","RÁPIDO"};preset.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,modes));content.addView(preset);
        LinearLayout c=card("SENSITIVITY TUNER","Ajusta cada parámetro entre 0 y 200.");
        SeekBar[] bars=new SeekBar[names.length];TextView[] vals=new TextView[names.length];
        for(int i=0;i<names.length;i++){final int k=i;LinearLayout r=col();LinearLayout rr=row();rr.addView(txt(names[i],12,Color.WHITE),new LinearLayout.LayoutParams(0,-2,1));vals[i]=txt("",12,CYAN);rr.addView(vals[i]);r.addView(rr);bars[i]=new SeekBar(this);bars[i].setMax(200);bars[i].setProgress(prefs.getInt("sens_"+i,defs[i]));vals[i].setText(""+bars[i].getProgress());bars[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){vals[k].setText(""+p);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});r.addView(bars[i]);c.addView(r);}
        preset.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){boolean first=true;public void onNothingSelected(android.widget.AdapterView<?>a){}public void onItemSelected(android.widget.AdapterView<?>a,View v,int p,long id){if(first){first=false;return;}int[][] sets={{95,90,85,80,50,75,48},{88,82,78,72,42,68,45},{95,90,85,80,50,75,48},{100,98,92,88,62,85,52}};for(int i=0;i<bars.length;i++)bars[i].setProgress(sets[p][i]);}});
        button(c,"SAVE PROFILE",CYAN,()->{SharedPreferences.Editor e=prefs.edit();for(int i=0;i<bars.length;i++)e.putInt("sens_"+i,bars[i].getProgress());e.apply();toast("Perfil guardado.");});
        button(c,"COPY VALUES",PINK,()->{StringBuilder s=new StringBuilder("NEON ARENA / FREE FIRE\n");for(int i=0;i<bars.length;i++)s.append(names[i]).append(": ").append(bars[i].getProgress()).append("\n");((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Sensitivity",s));toast("Valores copiados.");});
    }
    EditText edit(String val,String hint){EditText e=new EditText(this);e.setText(val);e.setHint(hint);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.GRAY);return e;}
    void macros(){heading("MACRO STUDIO","Crea secuencias, toques repetidos y deslizamientos. Configura el disparador desde un teclado físico.");
        LinearLayout c=card("MACRO BUILDER","Formato: TECLA*REPETICIONES = x,y,espera_ms ; x,y,x2,y2,duración_ms,espera_ms\nEjemplo: F*5 = 900,500,80\nDeslizar: G = 300,500,800,500,350,100");
        EditText macro=edit(prefs.getString("macros",""),"F*5 = 900,500,80");macro.setMinLines(4);macro.setGravity(Gravity.TOP);c.addView(macro);
        LinearLayout recorder=col();recorder.setPadding(dp(10),dp(10),dp(10),dp(10));recorder.setBackground(shape(Color.rgb(10,18,34),PINK));
        TextView recTitle=txt("TOUCH RECORDER  /  STEP BUILDER",12,PINK);recorder.addView(recTitle);
        EditText trigger=edit("F","Tecla disparadora (ej. F)"), repeat=edit("1","Repeticiones 1-100"), x=edit("900","X"), y=edit("500","Y"), x2=edit("1100","X final"), y2=edit("500","Y final"), duration=edit("250","Duración swipe ms"), delay=edit("80","Pausa ms");
        LinearLayout fields=row();for(EditText field:new EditText[]{trigger,repeat,x,y,x2,y2,duration,delay}){field.setSingleLine(true);field.setTextSize(11);fields.addView(field,new LinearLayout.LayoutParams(0,dp(48),1));}recorder.addView(fields);
        button(recorder,"● RECORD TAP STEP",CYAN,()->appendStep(macro,trigger,repeat,x,y,null,null,null,delay));
        button(recorder,"↗ RECORD SWIPE STEP",PURPLE,()->appendStep(macro,trigger,repeat,x,y,x2,y2,duration,delay));
        c.addView(recorder);
        button(c,"SAVE & VALIDATE MACROS",CYAN,()->{try{int count=Macro.parse(macro.getText().toString()).size();prefs.edit().putString("macros",macro.getText().toString()).apply();toast(count+" macros guardadas.");}catch(Exception e){toast(e.getMessage());}});
        Switch active=new Switch(this);active.setText("ENABLE KEYBOARD MACROS");active.setTextColor(Color.WHITE);active.setChecked(prefs.getBoolean("on",false));c.addView(active);active.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("on",b).apply());
        button(c,"OPEN ACCESSIBILITY SETTINGS",PINK,()->startActivity(new Intent("android.settings.ACCESSIBILITY_SETTINGS")));
        button(c,"ADD SAMPLE REPEATED TAP",PURPLE,()->{macro.append((macro.length()==0?"":"\n")+"F*5 = 900,500,80");});
        card("RECORDING NOTE","El constructor permite registrar manualmente coordenadas de toque y swipe, con repetición y retardos. La grabación automática de cada toque dentro de juegos está limitada por Android y no se simula como si ya estuviera disponible.");
    }
    void mouse(){heading("MOUSE LAB","Ajustes reales del puntero Android y diagnóstico del mouse conectado.");
        card("HARDWARE DPI","El DPI físico del sensor no puede modificarse desde una app Android genérica. Cámbialo con el botón DPI del mouse o con la utilidad oficial del fabricante. Esta app no falsifica ese ajuste.");
        LinearLayout c=card("ANDROID POINTER SPEED","Controla la velocidad del cursor del sistema (no cambia el CPI/DPI físico).");
        SeekBar b=new SeekBar(this);b.setMax(14);b.setProgress(prefs.getInt("pointer",7));TextView value=txt("Velocidad: "+(b.getProgress()-7),15,CYAN);c.addView(value);c.addView(b);b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){value.setText("Velocidad: "+(p-7));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});button(c,"APPLY POINTER SPEED",CYAN,()->{int p=b.getProgress()-7;prefs.edit().putInt("pointer",b.getProgress()).apply();Intent i=new Intent(this,MainActivity.class);i.putExtra("tab",2);startActivity(i);toast("Abre el panel Mouse para aplicar el ajuste mediante Shizuku.");});
        button(c,"OPEN ANDROID SETTINGS",PINK,()->startActivity(new Intent(Settings.ACTION_SETTINGS)));
        card("MOUSE TEST","Conecta tu mouse USB-C OTG o Bluetooth y prueba movimiento, rueda y botones en esta pantalla.");
    }
    void tools(){heading("SYSTEM & GAME TOOLS","Panel de utilidades inspirado en los hubs gaming de consola.");
        LinearLayout c=card("GAME HUB","Añade accesos directos y abre herramientas del sistema.");
        button(c,"OPEN ADVANCED DISPLAY / SHIZUKU",CYAN,()->startActivity(new Intent(this,MainActivity.class)));
        button(c,"OPEN NOTIFICATION SETTINGS",PINK,()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
        button(c,"OPEN BATTERY SETTINGS",PURPLE,()->startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        button(c,"START FLOATING HUD",CYAN,()->enableOverlay());
        card("COMPATIBILITY","El refresco máximo, rendimiento térmico, resolución y funciones de mapeo dependen del hardware, versión de Android y permisos concedidos.");
    }
    void appendStep(EditText target,EditText key,EditText repeats,EditText x,EditText y,EditText x2,EditText y2,EditText duration,EditText delay){
        try{
            String k=key.getText().toString().trim().toUpperCase(Locale.ROOT);int r=Integer.parseInt(repeats.getText().toString().trim());
            int px=Integer.parseInt(x.getText().toString().trim()),py=Integer.parseInt(y.getText().toString().trim()),wait=Integer.parseInt(delay.getText().toString().trim());
            if(!k.matches("[A-Z0-9_]+")||r<1||r>100||px<0||py<0||px>10000||py>10000||wait<0||wait>60000)throw new IllegalArgumentException();
            String step;
            if(x2==null)step=px+","+py+","+wait;
            else{int ex=Integer.parseInt(x2.getText().toString().trim()),ey=Integer.parseInt(y2.getText().toString().trim()),dur=Integer.parseInt(duration.getText().toString().trim());if(ex<0||ey<0||ex>10000||ey>10000||dur<1||dur>10000)throw new IllegalArgumentException();step=px+","+py+","+ex+","+ey+","+dur+","+wait;}
            String all=target.getText().toString();String header=k+"*"+r+" = ";
            if(all.trim().isEmpty())target.setText(header+step);
            else{String[] lines=all.split("\\n");boolean found=false;for(int i=0;i<lines.length;i++){if(lines[i].trim().toUpperCase(Locale.ROOT).startsWith(k+"*")){lines[i]+=" ; "+step;found=true;break;}}if(found){StringBuilder b=new StringBuilder();for(String line:lines){if(b.length()>0)b.append("\\n");b.append(line);}target.setText(b.toString());}else target.append("\\n"+header+step);}
            Toast.makeText(this,"Paso registrado en la macro.",Toast.LENGTH_SHORT).show();
        }catch(Exception e){Toast.makeText(this,"Revisa tecla, coordenadas, repetición y tiempos.",Toast.LENGTH_LONG).show();}
    }
    void enableOverlay(){if(!Settings.canDrawOverlays(this)){Intent i=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()));startActivity(i);toast("Permite mostrar sobre otras apps y vuelve a pulsar.");return;}startService(new Intent(this,FloatingMenuService.class));toast("Floating HUD activado.");}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}