package com.kuki.agent;
import android.content.*;
public class Prefs {
    public static SharedPreferences sp(Context c){return c.getSharedPreferences("aiko",Context.MODE_PRIVATE);}
    public static String endpoint(Context c){return sp(c).getString("endpoint","https://anime-world-api-ten.vercel.app");}
    public static String key(Context c){return sp(c).getString("key","");}
    public static String name(Context c){return sp(c).getString("name","Aiko");}
    public static boolean speak(Context c){return sp(c).getBoolean("speak",true);}
    public static void save(Context c,String ep,String k,String n,boolean s){
        sp(c).edit().putString("endpoint",ep.trim().replaceAll("/+$","")).putString("key",k.trim())
        .putString("name",n.trim().isEmpty()?"Aiko":n.trim()).putBoolean("speak",s).apply();}
}
