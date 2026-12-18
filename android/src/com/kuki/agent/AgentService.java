package com.kuki.agent;
import android.accessibilityservice.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Accessibility control core: screen reading + tap/type/scroll execution.
 *  Approach follows the Joyride (MIT, github.com/fundotinc/joyride) model —
 *  an accessibility service named "<Assistant> Controls" that acts only on
 *  explicit user commands, with a visible overlay and a Stop button.
 *  Implementation here is original, written for Kuki's own brain API. */
public class AgentService extends AccessibilityService {
    public static AgentService instance;
    private WindowManager wm; private View overlay; private TextView overlayText;
    public volatile boolean stopRequested=false;

    @Override public void onServiceConnected(){ instance=this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e){}
    @Override public void onInterrupt(){}
    @Override public boolean onUnbind(Intent i){ instance=null; hideOverlay(); return super.onUnbind(i); }
    public static boolean isOn(){ return instance!=null; }

    // ---------- screen context ----------
    public String screenContext(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null) return "(no window content)";
        StringBuilder sb=new StringBuilder();
        sb.append("App: ").append(root.getPackageName()).append("\nVisible elements:\n");
        collect(root,sb,0,new int[]{0});
        String s=sb.toString();
        return s.length()>6000?s.substring(0,6000):s;
    }
    private void collect(AccessibilityNodeInfo n,StringBuilder sb,int depth,int[] count){
        if(n==null||count[0]>120) return;
        CharSequence t=n.getText(), d=n.getContentDescription();
        String label=(t!=null&&t.length()>0)?t.toString():(d!=null?d.toString():"");
        if(!label.trim().isEmpty()){
            Rect r=new Rect(); n.getBoundsInScreen(r);
            sb.append("- \"").append(label.trim().replace("\n"," ")).append("\"");
            if(n.isClickable()) sb.append(" [tappable]");
            if(n.isEditable()) sb.append(" [text field]");
            sb.append(" @").append(r.centerX()).append(",").append(r.centerY()).append("\n");
            count[0]++;
        }
        for(int i=0;i<n.getChildCount();i++){ AccessibilityNodeInfo c=n.getChild(i); collect(c,sb,depth+1,count); if(c!=null)c.recycle(); }
    }

    // ---------- actions ----------
    public boolean tapText(String text){
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null) return false;
        List<AccessibilityNodeInfo> hits=root.findAccessibilityNodeInfosByText(text);
        for(AccessibilityNodeInfo h:hits){
            AccessibilityNodeInfo cur=h;
            for(int i=0;i<5&&cur!=null;i++){
                if(cur.isClickable()&&cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                cur=cur.getParent();
            }
            Rect r=new Rect(); h.getBoundsInScreen(r);
            if(r.width()>0) return tapXY(r.centerX(),r.centerY());
        }
        return false;
    }
    public boolean tapXY(float x,float y){
        Path p=new Path(); p.moveTo(x,y);
        GestureDescription g=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p,0,80)).build();
        return dispatchGesture(g,null,null);
    }
    public boolean typeText(String text){
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null) return false;
        AccessibilityNodeInfo f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if(f==null) f=findEditable(root);
        if(f==null) return false;
        f.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle b=new Bundle(); b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);
        return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b);
    }
    private AccessibilityNodeInfo findEditable(AccessibilityNodeInfo n){
        if(n==null) return null;
        if(n.isEditable()) return n;
        for(int i=0;i<n.getChildCount();i++){ AccessibilityNodeInfo r=findEditable(n.getChild(i)); if(r!=null) return r; }
        return null;
    }
    public boolean scroll(String dir){
        int w=getResources().getDisplayMetrics().widthPixels, h=getResources().getDisplayMetrics().heightPixels;
        Path p=new Path();
        if("up".equals(dir)){ p.moveTo(w/2f,h*0.35f); p.lineTo(w/2f,h*0.75f); }
        else { p.moveTo(w/2f,h*0.75f); p.lineTo(w/2f,h*0.35f); }
        GestureDescription g=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p,0,350)).build();
        return dispatchGesture(g,null,null);
    }
    public boolean global(String what){
        if("back".equals(what)) return performGlobalAction(GLOBAL_ACTION_BACK);
        if("home".equals(what)) return performGlobalAction(GLOBAL_ACTION_HOME);
        if("recents".equals(what)) return performGlobalAction(GLOBAL_ACTION_RECENTS);
        if("notifications".equals(what)) return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        return false;
    }
    public boolean openApp(String name){
        PackageManager pm=getPackageManager();
        Intent main=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps=pm.queryIntentActivities(main,0);
        String q=name.toLowerCase().trim(); ResolveInfo best=null;
        for(ResolveInfo ri:apps){
            String label=ri.loadLabel(pm).toString().toLowerCase();
            if(label.equals(q)){ best=ri; break; }
            if(best==null&&(label.contains(q)||q.contains(label))) best=ri;
        }
        if(best==null) return false;
        Intent i=pm.getLaunchIntentForPackage(best.activityInfo.packageName);
        if(i==null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); return true;
    }
    /** Execute a JSON action plan from the brain. Returns a human log. */
    public String executePlan(JSONArray actions) throws Exception{
        StringBuilder log=new StringBuilder();
        for(int i=0;i<actions.length()&&!stopRequested;i++){
            JSONObject a=actions.getJSONObject(i);
            String type=a.optString("type","");
            boolean ok=false; String desc=type;
            if(type.equals("open_app")){ desc="Open "+a.optString("app"); ok=openApp(a.optString("app")); }
            else if(type.equals("tap_text")){ desc="Tap \""+a.optString("text")+"\""; ok=tapText(a.optString("text")); }
            else if(type.equals("tap")){ desc="Tap "+a.optInt("x")+","+a.optInt("y"); ok=tapXY(a.optInt("x"),a.optInt("y")); }
            else if(type.equals("type")){ desc="Type \""+a.optString("text")+"\""; ok=typeText(a.optString("text")); }
            else if(type.equals("scroll")){ desc="Scroll "+a.optString("direction","down"); ok=scroll(a.optString("direction","down")); }
            else if(type.equals("back")||type.equals("home")||type.equals("recents")||type.equals("notifications")){ ok=global(type); }
            else if(type.equals("wait")){ Thread.sleep(Math.min(5000,a.optInt("ms",800))); ok=true; }
            log.append(ok?"✓ ":"✗ ").append(desc).append("\n");
            Thread.sleep(650);
        }
        if(stopRequested) log.append("Stopped by you.\n");
        return log.toString();
    }

    // ---------- overlay ----------
    public void showOverlay(final String text){
        new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){
            if(overlay==null){
                wm=(WindowManager)getSystemService(WINDOW_SERVICE);
                LinearLayout bar=new LinearLayout(AgentService.this);
                bar.setOrientation(LinearLayout.HORIZONTAL); bar.setGravity(Gravity.CENTER_VERTICAL);
                bar.setPadding(dp(18),dp(10),dp(10),dp(10));
                android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
                bg.setColor(Color.argb(235,29,29,31)); bg.setCornerRadius(dp(28)); bar.setBackground(bg);
                overlayText=new TextView(AgentService.this);
                overlayText.setTextColor(Color.WHITE); overlayText.setTextSize(14);
                Button stop=new Button(AgentService.this);
                stop.setText("Stop"); stop.setTextColor(Color.WHITE); stop.setTextSize(14);
                android.graphics.drawable.GradientDrawable sb=new android.graphics.drawable.GradientDrawable();
                sb.setColor(Color.rgb(0,113,227)); sb.setCornerRadius(dp(20)); stop.setBackground(sb);
                stop.setPadding(dp(22),dp(6),dp(22),dp(6));
                stop.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ stopRequested=true; hideOverlay(); }});
                bar.addView(overlayText); bar.addView(stop);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2); lp.leftMargin=dp(12);
                stop.setLayoutParams(lp);
                WindowManager.LayoutParams p=new WindowManager.LayoutParams(-2,-2,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
                p.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL; p.y=dp(48);
                overlay=bar; wm.addView(bar,p);
            }
            overlayText.setText("●  "+text);
        }});
    }
    public void hideOverlay(){
        new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){
            if(overlay!=null&&wm!=null){ try{wm.removeView(overlay);}catch(Exception ignored){} overlay=null; }
        }});
    }
    private int dp(int v){ return Math.round(v*getResources().getDisplayMetrics().density); }
}
