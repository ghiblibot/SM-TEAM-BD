package com.smteam.datavault;

import android.content.Context;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Downloads publicly accessible pages and linked assets from one site, without bypassing access controls. */
public class WebsiteArchiver {
    public interface Listener {
        void onProgress(String message);
        void onFinished(File folder, String message);
    }
    private final Context context;
    private final Listener listener;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private static final int MAX_PAGES=80, MAX_ASSETS=250;
    private static final long MAX_TOTAL=300L*1024*1024, MAX_ITEM=80L*1024*1024;
    private long totalBytes=0;
    private int assetCount=0;
    private final Map<String,String> pageFiles=new LinkedHashMap<>();
    private final Map<String,String> assetFiles=new HashMap<>();
    private final Queue<String> queue=new ArrayDeque<>();
    private final Set<String> visited=new HashSet<>();
    private File root;

    public WebsiteArchiver(Context c, Listener l){context=c.getApplicationContext();listener=l;}
    public void cancel(){cancelled.set(true);}

    public void start(String raw){
        new Thread(()->run(raw),"website-archiver").start();
    }
    private void progress(String s){listener.onProgress(s);}
    private void run(String raw){
        try{
            URL start=new URL(raw);
            if(!"http".equalsIgnoreCase(start.getProtocol()) && !"https".equalsIgnoreCase(start.getProtocol())) throw new IOException("Only HTTP/HTTPS websites are supported.");
            String host=start.getHost().toLowerCase(Locale.US);
            root=new File(context.getFilesDir(),"sites/"+safe(host)+"_"+System.currentTimeMillis());
            File pages=new File(root,"pages"), assets=new File(root,"videos");
            if(!pages.mkdirs()&&!pages.isDirectory())throw new IOException("Cannot create website folder.");
            assets.mkdirs();
            String first=normalize(start.toString()); queue.add(first); pageFiles.put(first,"pages/page_1.html");
            while(!queue.isEmpty() && visited.size()<MAX_PAGES && !cancelled.get()){
                String pageUrl=queue.remove();
                if(!visited.add(pageUrl))continue;
                progress("Saving page "+visited.size()+" of up to "+MAX_PAGES+"…");
                HttpURLConnection conn=open(pageUrl);
                try{
                    String type=conn.getContentType();
                    if(type!=null && !type.toLowerCase(Locale.US).contains("html"))continue;
                    byte[] body=readLimited(conn.getInputStream(),2*1024*1024);
                    Document doc=Jsoup.parse(new String(body,java.nio.charset.Charset.forName(charset(conn.getContentType()))),pageUrl);
                    doc.select("script, base").remove(); // keep the offline copy local and avoid active remote scripts
                    Elements elements=doc.select("video[src], source[src], [data-src], link[href]");
                    for(Element el:elements){
                        if(cancelled.get())break;
                        String attr=el.hasAttr("src")?"src":(el.hasAttr("data-src")?"data-src":"href");
                        String abs=el.absUrl(attr);
                        if(abs.isEmpty())continue;
                        String tag=el.tagName().toLowerCase(Locale.US);
                        if(tag.equals("link"))continue;
                        String local=saveAsset(abs,assets);
                        if(local!=null)el.attr(attr,"../"+local);
                        else if(tag.equals("img")||tag.equals("video")||tag.equals("audio")||tag.equals("source"))el.removeAttr(attr);
                    }
                    // Rewrite same-site links to downloaded local pages; enqueue new pages.
                    for(Element a:doc.select("a[href]")){
                        String abs=a.absUrl("href");
                        if(abs.isEmpty())continue;
                        String clean=normalize(abs);
                        if(isVideoUrl(clean)){
                            String video=saveAsset(clean,assets);
                            if(video!=null){a.attr("href","../"+video);a.attr("download","");}
                            else a.attr("href","#");
                            continue;
                        }
                        try{
                            URL u=new URL(clean);
                            if(u.getHost().equalsIgnoreCase(host) && ("http".equals(u.getProtocol())||"https".equals(u.getProtocol()))){
                                if(!pageFiles.containsKey(clean) && pageFiles.size()<MAX_PAGES){
                                    pageFiles.put(clean,"pages/page_"+(pageFiles.size()+1)+".html");
                                    queue.add(clean);
                                }
                                String local=pageFiles.get(clean);
                                if(local!=null)a.attr("href",relativePage(pageFiles.get(pageUrl),local));
                            } else a.attr("href","#");
                        }catch(Exception ignored){a.attr("href","#");}
                    }
                    doc.outputSettings().prettyPrint(true).charset("UTF-8");
                    File out=new File(root,pageFiles.get(pageUrl));
                    out.getParentFile().mkdirs();
                    try(Writer w=new OutputStreamWriter(new FileOutputStream(out),"UTF-8")){w.write(doc.outerHtml());}
                    totalBytes+=out.length();
                    if(totalBytes>MAX_TOTAL)throw new IOException("Reached 300 MB website limit.");
                }finally{conn.disconnect();}
            }
            if(cancelled.get())throw new IOException("Saving cancelled.");
            if(visited.isEmpty())throw new IOException("No public HTML page could be saved.");
            writeIndex();
            listener.onFinished(root,"Saved "+visited.size()+" pages and "+assetCount+" media/assets ("+human(totalBytes)+").");
        }catch(Exception e){listener.onFinished(root,e.getMessage()==null?"Website save failed.":e.getMessage());}
    }
    private String saveAsset(String raw,File assets){
        try{
            String url=normalize(raw);
            if(assetFiles.containsKey(url))return assetFiles.get(url);
            if(assetCount>=MAX_ASSETS || totalBytes>=MAX_TOTAL)return null;
            URL u=new URL(url);
            HttpURLConnection c=open(url);
            try{
                int code=c.getResponseCode(); if(code<200||code>=300)return null;
                String ct=c.getContentType()==null?"":c.getContentType().toLowerCase(Locale.US);
                if(!isVideoType(ct,u.getPath()))return null;
                byte[] data=readLimited(c.getInputStream(),(int)Math.min(MAX_ITEM,MAX_TOTAL-totalBytes));
                if(data.length==0)return null;
                String ext=extension(u.getPath(),ct);
                String name="asset_"+(++assetCount)+ext;
                File f=new File(assets,name);
                try(FileOutputStream o=new FileOutputStream(f)){o.write(data);}
                totalBytes+=data.length;
                String rel="videos/"+name;assetFiles.put(url,rel);return rel;
            }finally{c.disconnect();}
        }catch(Exception e){return null;}
    }
    private HttpURLConnection open(String s)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(s).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent","SM-DataVault/1.1 (offline personal archive)");
        c.setRequestProperty("Accept","text/html,application/xhtml+xml,image/*,video/*,audio/*,*/*;q=0.7");
        return c;
    }
    private byte[] readLimited(InputStream in,int limit)throws Exception{
        try(InputStream x=in;ByteArrayOutputStream b=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=x.read(buf))!=-1){if(cancelled.get())throw new IOException("Cancelled");if(b.size()+n>limit)throw new IOException("A page or file exceeded its size limit.");b.write(buf,0,n);}return b.toByteArray();
        }
    }
    private void writeIndex()throws Exception{
        String first=pageFiles.values().iterator().next();
        String html="<!doctype html><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>Saved website</title><h2>Website saved offline</h2><p>Open the saved pages below.</p><p><a href='"+first+"'>Open saved home page</a></p><ul>";
        for(Map.Entry<String,String> e:pageFiles.entrySet())html+="<li><a href='"+e.getValue()+"'>"+escape(e.getKey())+"</a></li>";
        html+="</ul>";
        try(Writer w=new OutputStreamWriter(new FileOutputStream(new File(root,"index.html")),"UTF-8")){w.write(html);}
    }
    private String normalize(String s)throws Exception{URL u=new URL(s);String p=u.getProtocol().toLowerCase(Locale.US)+"://"+u.getAuthority().toLowerCase(Locale.US)+u.getPath();String q=u.getQuery();return p+(q==null||q.isEmpty()?"":"?"+q);}
    private String relativePage(String from,String to){return new File(to).getName();}
    private String safe(String s){return s.replaceAll("[^A-Za-z0-9._-]","_");}
    private boolean isVideoType(String type,String path){
        String p=path.toLowerCase(Locale.US);
        return type.startsWith("video/")||p.matches(".*\\.(mp4|webm|mov|m4v|3gp|ogv)$");
    }
    private boolean isVideoUrl(String url){
        try{return new URL(url).getPath().toLowerCase(Locale.US).matches(".*\\.(mp4|webm|mov|m4v|3gp|ogv)$");}
        catch(Exception e){return false;}
    }
    private String extension(String path,String type){int i=path.lastIndexOf('.');if(i>=0&&path.length()-i<=6)return safe(path.substring(i));if(type.contains("jpeg"))return ".jpg";if(type.contains("png"))return ".png";if(type.contains("gif"))return ".gif";if(type.contains("webp"))return ".webp";if(type.contains("mp4"))return ".mp4";if(type.contains("mpeg"))return ".mp3";if(type.contains("css"))return ".css";return ".mp4";}
    private String charset(String ct){if(ct!=null){for(String p:ct.split(";"))if(p.trim().toLowerCase(Locale.US).startsWith("charset="))return p.trim().substring(8).replace("\"","");}return "UTF-8";}
    private String human(long n){return String.format(Locale.US,"%.1f MB",n/1048576d);}
    private String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
}