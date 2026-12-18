package com.kuki.agent;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Kuki's own brain. Talks to HIS API (default: his character API on Vercel),
 *  never to a third-party assistant brand. Contract: POST {endpoint}/api/chat
 *  header x-api-key, body {message, session_id, context:{...}} ->
 *  {ok, reply, actions?:[{type:open_app|tap_text|tap|type|scroll|back|home|wait,...}]}
 *  If the brain returns no actions array, the app falls back to local intents. */
public class Brain {
    public static class Result{ public String reply=""; public JSONArray actions=null; public String error=null; }

    public static Result ask(Context ctx,String command,String screen){
        Result r=new Result();
        try{
            String prompt=
              "You are "+Prefs.name(ctx)+", Kuki's own phone assistant. He said: \""+command+"\"\n"+
              "Current phone screen:\n"+screen+"\n\n"+
              "Reply to Kuki naturally in one or two short sentences. "+
              "If the request needs phone actions, ALSO end your reply with a JSON block exactly like:\n"+
              "```json\n{\"actions\":[{\"type\":\"open_app\",\"app\":\"WhatsApp\"}]}\n```\n"+
              "Allowed action types: open_app{app}, tap_text{text}, tap{x,y}, type{text}, "+
              "scroll{direction:down|up}, back, home, recents, notifications, wait{ms}. "+
              "Use tap_text with exact visible labels from the screen above. Keep the plan short.";
            JSONObject body=new JSONObject();
            body.put("message",prompt);
            body.put("session_id","kuki-phone-agent");
            JSONObject context=new JSONObject();
            context.put("source","kuki-agent-android"); context.put("command",command);
            body.put("context",context);

            URL url=new URL(Prefs.endpoint(ctx)+"/api/chat");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setRequestMethod("POST"); c.setConnectTimeout(20000); c.setReadTimeout(60000);
            c.setRequestProperty("Content-Type","application/json");
            if(!Prefs.key(ctx).isEmpty()) c.setRequestProperty("x-api-key",Prefs.key(ctx));
            c.setDoOutput(true);
            try(OutputStream os=c.getOutputStream()){ os.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            int code=c.getResponseCode();
            InputStream is=code<400?c.getInputStream():c.getErrorStream();
            String resp=readAll(is);
            if(code>=400){ r.error="Brain replied HTTP "+code+". Check endpoint and key in Settings."; return r; }
            JSONObject j=new JSONObject(resp);
            r.reply=j.optString("reply",j.optString("message",""));
            if(j.has("actions")&&j.optJSONArray("actions")!=null) r.actions=j.getJSONArray("actions");
            else r.actions=extractActions(r.reply);
            if(r.actions!=null) r.reply=stripJson(r.reply);
            if(r.reply.trim().isEmpty()) r.reply="Done.";
        }catch(Exception e){ r.error="Could not reach your brain: "+e.getMessage(); }
        return r;
    }
    static JSONArray extractActions(String reply){
        try{
            int s=reply.indexOf("{\"actions\""); if(s<0) s=reply.indexOf("{ \"actions\"");
            if(s<0) return null;
            int e=reply.lastIndexOf('}'); if(e<=s) return null;
            JSONObject j=new JSONObject(reply.substring(s,e+1));
            return j.optJSONArray("actions");
        }catch(Exception ex){ return null; }
    }
    static String stripJson(String reply){
        int s=reply.indexOf("```json"); if(s<0) s=reply.indexOf("{\"actions\"");
        return (s>=0?reply.substring(0,s):reply).trim();
    }
    private static String readAll(InputStream is)throws Exception{
        if(is==null) return "";
        ByteArrayOutputStream b=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n;
        while((n=is.read(buf))>0) b.write(buf,0,n);
        return b.toString("UTF-8");
    }

    /** Local fallback intents so the app works even before the brain plans actions. */
    public static JSONArray localIntent(String command){
        String c=command.toLowerCase().trim();
        try{
            JSONArray a=new JSONArray();
            if(c.equals("go home")||c.equals("home")){ a.put(new JSONObject().put("type","home")); return a; }
            if(c.equals("go back")||c.equals("back")){ a.put(new JSONObject().put("type","back")); return a; }
            if(c.contains("scroll down")){ a.put(new JSONObject().put("type","scroll").put("direction","down")); return a; }
            if(c.contains("scroll up")){ a.put(new JSONObject().put("type","scroll").put("direction","up")); return a; }
            if(c.startsWith("open ")){ a.put(new JSONObject().put("type","open_app").put("app",command.substring(5).trim())); return a; }
            if(c.startsWith("tap ")){ a.put(new JSONObject().put("type","tap_text").put("text",command.substring(4).trim())); return a; }
            if(c.startsWith("type ")){ a.put(new JSONObject().put("type","type").put("text",command.substring(5).trim())); return a; }
        }catch(Exception ignored){}
        return null;
    }
}
