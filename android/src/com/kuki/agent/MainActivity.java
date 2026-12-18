package com.kuki.agent;
import android.*;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.JSONArray;
import java.util.*;

/** Apple.com design language, scraped 18 Dec 2026 and reused as tokens:
 *  centered hero, huge tight headline (#1d1d1f), gray subhead (#6e6e73),
 *  blue text links with ">" (#0066cc), pill CTA (#0071e3), alternating
 *  white / #f5f5f7 sections, rounded tiles, translucent glass nav bar,
 *  generous whitespace, SF-like sans stack. No Apple logos or affiliation. */
public class MainActivity extends Activity {
    static final int INK=Color.rgb(29,29,31), GRAY=Color.rgb(110,110,115),
        LINK=Color.rgb(0,102,204), CTA=Color.rgb(0,113,227),
        BG=Color.WHITE, SOFT=Color.rgb(245,245,247), LINE=Color.rgb(210,210,215);
    LinearLayout root, nav; TextView statusLine, replyView, logView;
    EditText commandInput; Button micBtn;
    TextToSpeech tts; SpeechRecognizer recognizer; boolean listening=false;

    int dp(int v){ return Math.round(v*getResources().getDisplayMetrics().density); }
    TextView text(String s,float sp,int color,boolean bold){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        t.setLineSpacing(0,1.12f); return t;
    }
    TextView center(TextView t){ t.setGravity(Gravity.CENTER); return t; }
    Button pill(String label,boolean filled){
        Button b=new Button(this); b.setText(label); b.setTextSize(17); b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        GradientDrawable g=new GradientDrawable(); g.setCornerRadius(dp(28));
        if(filled){ g.setColor(CTA); b.setTextColor(Color.WHITE); }
        else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1),CTA); b.setTextColor(LINK); }
        b.setBackground(g); b.setPadding(dp(28),dp(12),dp(28),dp(12));
        b.setStateListAnimator(null); return b;
    }
    TextView link(String label){
        TextView t=text(label+"  ›",17,LINK,false); t.setPadding(dp(6),dp(8),dp(6),dp(8)); return t;
    }
    LinearLayout section(int bg){
        LinearLayout s=new LinearLayout(this); s.setOrientation(LinearLayout.VERTICAL);
        s.setBackgroundColor(bg); s.setPadding(dp(28),dp(44),dp(28),dp(44));
        s.setGravity(Gravity.CENTER_HORIZONTAL); return s;
    }
    LinearLayout tile(String title,String body){
        LinearLayout t=new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g=new GradientDrawable(); g.setColor(BG); g.setCornerRadius(dp(18));
        t.setBackground(g); t.setPadding(dp(24),dp(24),dp(24),dp(24));
        t.addView(text(title,21,INK,true));
        TextView b=text(body,15,GRAY,false); b.setPadding(0,dp(6),0,0); t.addView(b);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(14); t.setLayoutParams(lp); return t;
    }
    void addCentered(LinearLayout parent,View v,int topMargin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
        lp.gravity=Gravity.CENTER_HORIZONTAL; lp.topMargin=dp(topMargin);
        v.setLayoutParams(lp); parent.addView(v);
    }

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        tts=new TextToSpeech(this,new TextToSpeech.OnInitListener(){
            public void onInit(int s){ if(s==TextToSpeech.SUCCESS) tts.setLanguage(Locale.ENGLISH); }});
        buildHome();
    }
    @Override protected void onResume(){ super.onResume(); refreshStatus(); }
    @Override protected void onDestroy(){ if(tts!=null)tts.shutdown(); if(recognizer!=null)recognizer.destroy(); super.onDestroy(); }

    void shell(){
        LinearLayout outer=new LinearLayout(this); outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);
        // glass nav bar (apple.com globalnav: translucent, hairline, small links)
        nav=new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setBackgroundColor(Color.argb(204,251,251,253));
        nav.setPadding(dp(22),dp(10),dp(22),dp(10));
        TextView brand=text(Prefs.name(this),17,INK,true);
        nav.addView(brand);
        View spacer=new View(this); spacer.setLayoutParams(new LinearLayout.LayoutParams(0,1,1)); nav.addView(spacer);
        String[][] items={{"Control","c"},{"Setup","s"},{"Settings","g"}};
        for(final String[] it:items){
            TextView l=text(it[0],13,INK,false); l.setPadding(dp(12),dp(6),dp(12),dp(6));
            l.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                if(it[1].equals("c"))buildControl(); else if(it[1].equals("s"))buildSetup(); else buildSettings(); }});
            nav.addView(l);
        }
        outer.addView(nav);
        View hair=new View(this); hair.setBackgroundColor(LINE);
        hair.setLayoutParams(new LinearLayout.LayoutParams(-1,1)); outer.addView(hair);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));
        outer.addView(scroll);
        setContentView(outer);
    }

    void buildHome(){
        shell();
        String name=Prefs.name(this);
        LinearLayout hero=section(BG);
        addCentered(hero,center(text(name,48,INK,true)),24);
        addCentered(hero,center(text("Your phone. Your brain.\nJust say the word.",28,INK,true)),10);
        addCentered(hero,center(text("Voice control powered by your own AI —\nnot anyone else's.",17,GRAY,false)),14);
        Button start=pill("Start talking",true);
        start.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ buildControl(); }});
        addCentered(hero,start,22);
        TextView setup=link("Set up in two minutes");
        setup.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ buildSetup(); }});
        addCentered(hero,setup,6);
        statusLine=center(text("",14,GRAY,false));
        addCentered(hero,statusLine,14);
        root.addView(hero);

        LinearLayout soft=section(SOFT);
        addCentered(soft,center(text("What "+name+" can do",32,INK,true)),0);
        soft.addView(tile("Open anything","“Open WhatsApp.” “Open Camera.” Apps launch by name, hands-free."));
        soft.addView(tile("Tap and type","“Tap Send.” “Type hello.” "+name+" reads the screen and acts on what's really there."));
        soft.addView(tile("Scroll and go back","“Scroll down.” “Go back.” “Go home.” Simple words, done."));
        soft.addView(tile("Your brain, your rules","Every command goes to your own API endpoint. Change it any time in Settings. Nothing is branded, nothing is borrowed."));
        root.addView(soft);

        LinearLayout foot=section(BG);
        addCentered(foot,center(text("Private by design",32,INK,true)),0);
        addCentered(foot,center(text(name+" only acts when you ask, shows a Stop button\nwhile working, and never runs in the background on its own.",17,GRAY,false)),12);
        TextView credits=center(text("Accessibility approach inspired by Joyride (MIT). Interface follows the apple.com design language. Not affiliated with Apple or OpenAI.",12,GRAY,false));
        addCentered(foot,credits,28);
        root.addView(foot);
        refreshStatus();
    }

    void refreshStatus(){
        if(statusLine==null) return;
        boolean on=AgentService.isOn();
        boolean keyed=!Prefs.key(this).isEmpty();
        statusLine.setText((on?"● Controls on":"○ Controls off — finish Setup")+
            "   ·   "+(keyed?"Brain key saved":"Add your brain key in Settings"));
        statusLine.setTextColor(on?Color.rgb(0,128,0):GRAY);
    }

    void buildControl(){
        shell();
        String name=Prefs.name(this);
        LinearLayout hero=section(BG);
        addCentered(hero,center(text("Talk to "+name,40,INK,true)),8);
        addCentered(hero,center(text("Say it. Watch it happen.",21,GRAY,false)),8);
        micBtn=pill("🎙  Tap and speak",true);
        micBtn.setTextSize(19);
        micBtn.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ toggleListen(); }});
        addCentered(hero,micBtn,26);
        commandInput=new EditText(this);
        commandInput.setHint("Or type a command…  e.g. Open WhatsApp");
        commandInput.setTextSize(17); commandInput.setTextColor(INK);
        commandInput.setHintTextColor(GRAY); commandInput.setSingleLine(false);
        GradientDrawable ig=new GradientDrawable(); ig.setColor(SOFT); ig.setCornerRadius(dp(14));
        commandInput.setBackground(ig); commandInput.setPadding(dp(18),dp(14),dp(18),dp(14));
        LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(-1,-2); ilp.topMargin=dp(22);
        commandInput.setLayoutParams(ilp); hero.addView(commandInput);
        Button send=pill("Send command",false);
        send.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            String c=commandInput.getText().toString().trim();
            if(!c.isEmpty()) runCommand(c); }});
        addCentered(hero,send,14);
        root.addView(hero);

        LinearLayout soft=section(SOFT);
        soft.setGravity(Gravity.START);
        soft.addView(text(name+" says",24,INK,true));
        replyView=text("Nothing yet. Give "+name+" a command above.",17,INK,false);
        replyView.setPadding(0,dp(10),0,0); soft.addView(replyView);
        TextView logTitle=text("Actions",24,INK,true); logTitle.setPadding(0,dp(28),0,0); soft.addView(logTitle);
        logView=text("—",15,GRAY,false); logView.setPadding(0,dp(10),0,0); soft.addView(logView);
        root.addView(soft);

        LinearLayout trySec=section(BG);
        addCentered(trySec,center(text("Try saying",28,INK,true)),0);
        String[] examples={"Open WhatsApp","Scroll down","Go back","Go home","Tap Send"};
        for(final String ex:examples){
            TextView l=link("“"+ex+"”");
            l.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ runCommand(ex); }});
            addCentered(trySec,l,2);
        }
        root.addView(trySec);
    }

    void buildSetup(){
        shell();
        String name=Prefs.name(this);
        LinearLayout hero=section(BG);
        addCentered(hero,center(text("Setup",40,INK,true)),8);
        addCentered(hero,center(text("Two switches. That's it.",21,GRAY,false)),8);
        root.addView(hero);
        LinearLayout soft=section(SOFT); soft.setGravity(Gravity.START);
        soft.addView(tile("1. Turn on "+name+" Controls",
            "Android Settings → Accessibility → Installed apps → "+name+" Controls → On. "+
            "This is what lets "+name+" see the screen and tap for you. Android will warn you — that's normal for voice control."));
        Button open=pill("Open Accessibility settings",true);
        open.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            try{ startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch(Exception e){ toast("Open Settings → Accessibility manually."); } }});
        addCentered(soft,open,18);
        soft.addView(tile("2. Allow the microphone",
            "So "+name+" can hear you. Asked the first time you tap “Tap and speak”."));
        soft.addView(tile("3. Add your brain key",
            "Settings in this app → paste your API key once. Your endpoint is already set to your own API."));
        Button go=pill("Go to Settings",false);
        go.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ buildSettings(); }});
        addCentered(soft,go,18);
        statusLine=center(text("",14,GRAY,false)); addCentered(soft,statusLine,16);
        root.addView(soft);
        refreshStatus();
    }

    EditText field(String label,String value,boolean password,LinearLayout parent){
        TextView l=text(label,13,GRAY,true); l.setPadding(dp(4),dp(20),0,dp(6)); parent.addView(l);
        EditText e=new EditText(this); e.setText(value); e.setTextSize(16); e.setTextColor(INK);
        e.setSingleLine(true);
        if(password) e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        GradientDrawable g=new GradientDrawable(); g.setColor(BG); g.setCornerRadius(dp(12));
        g.setStroke(1,LINE); e.setBackground(g); e.setPadding(dp(16),dp(13),dp(16),dp(13));
        parent.addView(e); return e;
    }
    void buildSettings(){
        shell();
        LinearLayout hero=section(BG);
        addCentered(hero,center(text("Settings",40,INK,true)),8);
        addCentered(hero,center(text("Your brain. Your endpoint. Your key.",21,GRAY,false)),8);
        root.addView(hero);
        LinearLayout soft=section(SOFT); soft.setGravity(Gravity.START);
        final EditText ep=field("BRAIN ENDPOINT",Prefs.endpoint(this),false,soft);
        final EditText key=field("API KEY",Prefs.key(this),true,soft);
        final EditText nm=field("ASSISTANT NAME",Prefs.name(this),false,soft);
        final CheckBox speak=new CheckBox(this);
        speak.setText("Speak replies out loud"); speak.setTextSize(16); speak.setTextColor(INK);
        speak.setChecked(Prefs.speak(this)); speak.setPadding(0,dp(18),0,0); soft.addView(speak);
        Button save=pill("Save",true);
        save.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            Prefs.save(MainActivity.this,ep.getText().toString(),key.getText().toString(),
                nm.getText().toString(),speak.isChecked());
            toast("Saved."); buildHome(); }});
        addCentered(soft,save,24);
        TextView note=center(text("Commands go to POST {endpoint}/api/chat with your x-api-key.\nSee README for the action-plan contract.",13,GRAY,false));
        addCentered(soft,note,16);
        root.addView(soft);
    }

    // ---------- voice ----------
    void toggleListen(){
        if(listening){ if(recognizer!=null)recognizer.stopListening(); return; }
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7); return;
        }
        if(!SpeechRecognizer.isRecognitionAvailable(this)){ toast("Speech recognition is not available on this phone. Type instead."); return; }
        if(recognizer==null){
            recognizer=SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle p){ listening=true; micBtn.setText("●  Listening… tap to stop"); }
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float r){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){}
                public void onError(int e){ listening=false; micBtn.setText("🎙  Tap and speak");
                    toast("Didn't catch that. Try again, or type it."); }
                public void onResults(Bundle res){
                    listening=false; micBtn.setText("🎙  Tap and speak");
                    ArrayList<String> m=res.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(m!=null&&!m.isEmpty()){ commandInput.setText(m.get(0)); runCommand(m.get(0)); }
                }
                public void onPartialResults(Bundle p){
                    ArrayList<String> m=p.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(m!=null&&!m.isEmpty()) commandInput.setText(m.get(0));
                }
                public void onEvent(int t,Bundle p){}
            });
        }
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        recognizer.startListening(i);
    }

    // ---------- command pipeline ----------
    void runCommand(final String command){
        if(replyView==null) buildControl();
        replyView.setText("Thinking…");
        logView.setText("—");
        final AgentService svc=AgentService.instance;
        new Thread(new Runnable(){public void run(){
            String screen=svc!=null?svc.screenContext():"(controls off — screen not visible)";
            Brain.Result r=Brain.ask(MainActivity.this,command,screen);
            JSONArray plan=r.actions;
            String source="your brain";
            if(plan==null||plan.length()==0){ plan=Brain.localIntent(command); source="local fallback"; }
            String log="";
            if(plan!=null&&plan.length()>0){
                if(svc==null) log="Controls are off. Finish Setup first, then try again.";
                else{
                    svc.stopRequested=false;
                    svc.showOverlay(Prefs.name(MainActivity.this)+" is working");
                    try{ log=svc.executePlan(plan)+"("+source+")"; }
                    catch(Exception e){ log="Action failed: "+e.getMessage(); }
                    svc.hideOverlay();
                }
            } else log="No phone action in that reply.";
            final String reply=r.error!=null?r.error:r.reply;
            final String flog=log;
            runOnUiThread(new Runnable(){public void run(){
                if(replyView!=null) replyView.setText(reply);
                if(logView!=null) logView.setText(flog);
                if(Prefs.speak(MainActivity.this)&&tts!=null&&r.error==null)
                    tts.speak(reply,TextToSpeech.QUEUE_FLUSH,null,"aiko");
            }});
        }}).start();
    }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
}
