package com.smteam.datavault;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.GestureDetector;
import android.widget.FrameLayout;
import android.widget.*;
import android.content.*;
import android.net.Uri;
import android.text.TextUtils;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private Switch saveSwitch,useSwitch;
    private EditText urlInput,siteInput;
    private LinearLayout fileList,siteList,videoList;
    private TextView status,total,siteStatus;
    private File vault,sites;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private android.content.SharedPreferences prefs;
    private WebsiteArchiver activeArchiver;
    private WebView activeWebView;
    private final int bg=Color.rgb(8,13,27),panel=Color.rgb(20,29,49),cyan=Color.rgb(76,211,255),white=Color.WHITE;

    @Override public void onCreate(Bundle b){super.onCreate(b);vault=new File(getFilesDir(),"vault");vault.mkdirs();sites=new File(getFilesDir(),"sites");sites.mkdirs();prefs=getSharedPreferences("settings",MODE_PRIVATE);buildUi();refreshFiles();refreshSites();refreshVideos();}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(18,16,18,16);c.setBackgroundColor(panel);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,9,0,9);c.setLayoutParams(p);return c;}
    private void buildUi(){
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(bg);LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setPadding(20,28,20,24);sc.addView(page);setContentView(sc);
        page.addView(label("SM DataVault",29,cyan,true));TextView sub=label("YOUR PRIVATE OFFLINE VAULT",11,Color.LTGRAY,true);sub.setPadding(0,4,0,16);page.addView(sub);
        LinearLayout bal=card();bal.addView(label("SAVED CONTENT",12,Color.LTGRAY,true));total=label("0 MB",34,cyan,true);total.setPadding(0,7,0,2);bal.addView(total);bal.addView(label("Files and website copies stored on this phone",12,Color.LTGRAY,false));page.addView(bal);
        LinearLayout toggles=card();toggles.addView(label("CONTROLS",15,white,true));
        saveSwitch=new Switch(this);saveSwitch.setText("SAVE INTERNET");saveSwitch.setTextColor(white);saveSwitch.setChecked(prefs.getBoolean("save",false));saveSwitch.setPadding(0,12,0,8);saveSwitch.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("save",on).apply();say(on?"Saving enabled. Add a website or a direct file URL.":"Saving disabled.");});toggles.addView(saveSwitch);
        useSwitch=new Switch(this);useSwitch.setText("USE SAVED CONTENT");useSwitch.setTextColor(white);useSwitch.setChecked(prefs.getBoolean("use",false));useSwitch.setPadding(0,8,0,4);useSwitch.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("use",on).apply();say(on?"Offline use enabled.":"Offline use disabled.");refreshFiles();refreshSites();});toggles.addView(useSwitch);page.addView(toggles);
        LinearLayout web=card();web.addView(label("SAVE VIDEOS FROM WEBSITE",15,white,true));TextView help=label("Enter a public website URL. SM DataVault will look for directly downloadable video files only. Saved videos appear below and play inside this app.",12,Color.LTGRAY,false);help.setPadding(0,7,0,10);web.addView(help);
        siteInput=new EditText(this);siteInput.setSingleLine(true);siteInput.setHint("https://example.com");siteInput.setTextColor(white);siteInput.setHintTextColor(Color.GRAY);siteInput.setBackgroundColor(Color.rgb(35,46,68));web.addView(siteInput);
        Button saveSite=new Button(this);saveSite.setText("FIND & SAVE VIDEOS");saveSite.setOnClickListener(v->saveWebsite());web.addView(saveSite);
        siteStatus=label("Website saver ready.",12,cyan,false);siteStatus.setPadding(0,8,0,2);web.addView(siteStatus);page.addView(web);
        LinearLayout savedSites=card();savedSites.addView(label("SAVED WEBSITES",15,white,true));siteList=new LinearLayout(this);siteList.setOrientation(1);savedSites.addView(siteList);page.addView(savedSites);
        LinearLayout savedVideos=card();savedVideos.addView(label("MY VIDEOS",15,white,true));videoList=new LinearLayout(this);videoList.setOrientation(1);savedVideos.addView(videoList);page.addView(savedVideos);
        LinearLayout saver=card();saver.addView(label("SAVE A FILE",15,white,true));TextView fh=label("You can also save a direct HTTPS file link.",12,Color.LTGRAY,false);fh.setPadding(0,7,0,10);saver.addView(fh);
        urlInput=new EditText(this);urlInput.setSingleLine(true);urlInput.setHint("https://example.com/file.pdf");urlInput.setTextColor(white);urlInput.setHintTextColor(Color.GRAY);urlInput.setBackgroundColor(Color.rgb(35,46,68));saver.addView(urlInput);
        Button save=new Button(this);save.setText("SAVE FILE");save.setOnClickListener(v->download());saver.addView(save);page.addView(saver);
        LinearLayout saved=card();saved.addView(label("MY SAVED FILES",15,white,true));fileList=new LinearLayout(this);fileList.setOrientation(1);saved.addView(fileList);page.addView(saved);
        status=label("Ready.",12,cyan,false);status.setPadding(4,12,4,8);page.addView(status);
        TextView note=label("Only direct, publicly downloadable video files (such as MP4 or WebM) can be saved. Protected, login-only, DRM-protected, HLS/DASH streaming, dynamically generated or blocked videos may not be downloadable. Videos play inside this app; no separate file-opening app is needed.",11,Color.LTGRAY,false);note.setPadding(4,10,4,16);page.addView(note);
    }
    private void say(String s){runOnUiThread(()->status.setText(s));}
    private void saveWebsite(){
        if(!saveSwitch.isChecked()){siteStatus.setText("Turn SAVE INTERNET on first.");return;}
        String link=siteInput.getText().toString().trim();if(TextUtils.isEmpty(link)){siteStatus.setText("Enter a website URL.");return;}
        if(!link.matches("(?i)^https?://.+"))link="https://"+link;else if(link.regionMatches(true,0,"http://",0,7))link="https://"+link.substring(7);
        try{URL u=new URL(link);if(u.getHost().isEmpty())throw new Exception();}catch(Exception e){siteStatus.setText("Enter a valid website URL.");return;}
        siteStatus.setText("Starting website scan…");
        activeArchiver=new WebsiteArchiver(this,new WebsiteArchiver.Listener(){
            public void onProgress(String msg){runOnUiThread(()->siteStatus.setText(msg));}
            public void onFinished(File folder,String msg){runOnUiThread(()->{siteStatus.setText(msg);refreshSites();refreshVideos();refreshFilesTotal();});}
        });activeArchiver.start(link);
    }
    private void refreshVideos(){
        if(videoList==null)return;videoList.removeAllViews();int count=0;File[] folders=sites.listFiles();
        if(folders!=null)for(File folder:folders){File dir=new File(folder,"videos");File[] vids=dir.listFiles();if(vids==null)continue;for(File video:vids){if(!video.isFile())continue;count++;LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,7,0,7);TextView name=label(video.getName()+"\n"+size(video.length()),11,white,false);name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));row.addView(name);Button play=new Button(this);play.setText("PLAY");play.setOnClickListener(v->playVideo(video));row.addView(play);Button del=new Button(this);del.setText("DELETE");del.setOnClickListener(v->{video.delete();refreshVideos();refreshFilesTotal();});row.addView(del);videoList.addView(row);}}
        if(count==0)videoList.addView(label("No videos saved yet.",12,Color.LTGRAY,false));
    }
    private ExoPlayer activePlayer;
    private void playVideo(File file){
        getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);
        LinearLayout screen=new LinearLayout(this);screen.setOrientation(1);screen.setBackgroundColor(Color.BLACK);
        Button back=new Button(this);back.setText("BACK TO MY VIDEOS");back.setOnClickListener(v->{releasePlayer();getWindow().getDecorView().setSystemUiVisibility(0);buildUi();refreshFiles();refreshSites();refreshVideos();});screen.addView(back);
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);screen.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
        PlayerView playerView=new PlayerView(this);playerView.setSurfaceType(PlayerView.SURFACE_TYPE_TEXTURE_VIEW);playerView.setUseController(true);playerView.setKeepContentOnPlayerReset(true);
        frame.addView(playerView,new FrameLayout.LayoutParams(-1,-1));
        TextView hint=label("PINCH TO ZOOM · DOUBLE-TAP TO RESET/ZOOM · DRAG TO MOVE",10,Color.LTGRAY,true);hint.setGravity(Gravity.CENTER);screen.addView(hint);
        setContentView(screen);
        activePlayer=new ExoPlayer.Builder(this).build();playerView.setPlayer(activePlayer);
        activePlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)));activePlayer.prepare();activePlayer.play();
        activePlayer.addListener(new Player.Listener(){
            @Override public void onPlayerError(PlaybackException error){runOnUiThread(()->Toast.makeText(MainActivity.this,"Cannot decode this video: "+error.getErrorCodeName(),Toast.LENGTH_LONG).show());}
        });
        final float[] zoom={1f},x={0f},y={0f},lastX={0f},lastY={0f};
        ScaleGestureDetector scale=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){zoom[0]=Math.max(1f,Math.min(4f,zoom[0]*d.getScaleFactor()));applyVideoTransform(playerView,zoom[0],x[0],y[0]);return true;}
        });
        GestureDetector gestures=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDoubleTap(MotionEvent e){zoom[0]=zoom[0]>1.05f?1f:2.2f;x[0]=y[0]=0f;applyVideoTransform(playerView,zoom[0],0f,0f);return true;}
        });
        frame.setOnTouchListener((v,e)->{
            scale.onTouchEvent(e);gestures.onTouchEvent(e);
            if(e.getPointerCount()>1)return true;
            if(e.getAction()==MotionEvent.ACTION_DOWN){lastX[0]=e.getX();lastY[0]=e.getY();return zoom[0]>1.01f;}
            if(e.getAction()==MotionEvent.ACTION_MOVE&&zoom[0]>1.01f){x[0]+=e.getX()-lastX[0];y[0]+=e.getY()-lastY[0];lastX[0]=e.getX();lastY[0]=e.getY();applyVideoTransform(playerView,zoom[0],x[0],y[0]);return true;}
            return zoom[0]>1.01f;
        });
    }
    private void applyVideoTransform(PlayerView view,float zoom,float x,float y){view.setScaleX(zoom);view.setScaleY(zoom);view.setTranslationX(x);view.setTranslationY(y);}
    private void releasePlayer(){if(activePlayer!=null){activePlayer.release();activePlayer=null;}}
    private void refreshSites(){
        if(siteList==null)return;siteList.removeAllViews();File[] fs=sites.listFiles();if(fs==null||fs.length==0){siteList.addView(label("No websites saved yet.",12,Color.LTGRAY,false));return;}
        java.util.Arrays.sort(fs,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
        for(File f:fs){if(!f.isDirectory())continue;LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,8,0,8);TextView nm=label(f.getName()+"\n"+folderSize(f)+" · offline copy",11,white,false);nm.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));row.addView(nm);Button open=new Button(this);open.setText("OPEN");open.setEnabled(true);open.setOnClickListener(v->openSite(f));row.addView(open);Button del=new Button(this);del.setText("DELETE");del.setOnClickListener(v->{deleteTree(f);refreshSites();refreshVideos();refreshFilesTotal();});row.addView(del);siteList.addView(row);}
    }
    private void openSite(File f){
        if(!useSwitch.isChecked()){siteStatus.setText("Turn USE SAVED CONTENT on first.");Toast.makeText(this,"First turn on USE SAVED CONTENT.",Toast.LENGTH_LONG).show();return;}
        File index=new File(f,"pages/page_1.html");
        if(!index.exists()){index=new File(f,"index.html");}
        if(!index.exists()){siteStatus.setText("Saved website home page is missing.");Toast.makeText(this,"Saved website home page is missing.",Toast.LENGTH_LONG).show();return;}
        LinearLayout screen=new LinearLayout(this);screen.setOrientation(1);screen.setBackgroundColor(bg);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(8,6,8,6);
        Button back=new Button(this);back.setText("BACK");back.setOnClickListener(v->{activeWebView=null;buildUi();refreshFiles();refreshSites();});
        bar.addView(back);TextView heading=label("OFFLINE WEBSITE",14,cyan,true);heading.setPadding(12,0,0,0);bar.addView(heading);screen.addView(bar);
        activeWebView=new WebView(this);activeWebView.setBackgroundColor(Color.WHITE);
        activeWebView.getSettings().setJavaScriptEnabled(false);activeWebView.getSettings().setAllowFileAccess(true);activeWebView.getSettings().setAllowContentAccess(false);
        activeWebView.setWebViewClient(new WebViewClient());
        screen.addView(activeWebView,new LinearLayout.LayoutParams(-1,0,1));setContentView(screen);
        activeWebView.loadUrl(Uri.fromFile(index).toString());
    }
    @Override public void onBackPressed(){
        if(activeWebView!=null){if(activeWebView.canGoBack()){activeWebView.goBack();return;}activeWebView=null;buildUi();refreshFiles();refreshSites();refreshVideos();return;}
        super.onBackPressed();
    }
    private long folderSize(File f){long n=0;File[] a=f.listFiles();if(a!=null)for(File x:a)n+=x.isDirectory()?folderSize(x):x.length();return n;}
    private void deleteTree(File f){File[] a=f.listFiles();if(a!=null)for(File x:a)deleteTree(x);f.delete();}
    private void refreshFilesTotal(){refreshFiles();}
    private void download(){
        if(!saveSwitch.isChecked()){say("Turn SAVE INTERNET on first.");return;}String link=urlInput.getText().toString().trim();if(TextUtils.isEmpty(link)){say("Enter a direct HTTPS file link.");return;}Uri u=Uri.parse(link);if(!"https".equalsIgnoreCase(u.getScheme())||TextUtils.isEmpty(u.getHost())){say("Only valid HTTPS links are accepted.");return;}say("Downloading file…");
        worker.execute(()->{HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(link).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(true);c.connect();int code=c.getResponseCode();if(code<200||code>=300)throw new IOException("HTTP "+code);String n=new URL(link).getPath();n=n.substring(n.lastIndexOf('/')+1);if(n.isEmpty()||n.length()>90)n="saved_"+System.currentTimeMillis();n=n.replaceAll("[^A-Za-z0-9._-]","_");File out=new File(vault,System.currentTimeMillis()+"_"+n);try(InputStream in=c.getInputStream();FileOutputStream o=new FileOutputStream(out)){byte[] b=new byte[8192];int k;long count=0;while((k=in.read(b))!=-1){count+=k;if(count>100L*1024*1024)throw new IOException("File exceeds 100 MB limit");o.write(b,0,k);}}say("Saved successfully: "+n);runOnUiThread(this::refreshFiles);}catch(Exception e){say("Save failed: "+e.getMessage());}finally{if(c!=null)c.disconnect();}});
    }
    private void refreshFiles(){
        if(fileList==null)return;fileList.removeAllViews();File[] fs=vault.listFiles();long sum=0;if(fs!=null)for(File f:fs)if(f.isFile())sum+=f.length();if(sites!=null)sum+=folderSize(sites);total.setText(size(sum));
        if(fs==null||fs.length==0){fileList.addView(label("No individual files saved yet.",12,Color.LTGRAY,false));return;}
        for(File f:fs){if(!f.isFile())continue;LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,8,0,8);TextView nm=label(f.getName()+"\n"+size(f.length()),11,white,false);nm.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));row.addView(nm);Button open=new Button(this);open.setText("OPEN");open.setEnabled(useSwitch!=null&&useSwitch.isChecked());open.setOnClickListener(v->open(f));row.addView(open);Button del=new Button(this);del.setText("DELETE");del.setOnClickListener(v->{f.delete();refreshFiles();say("Deleted from this phone.");});row.addView(del);fileList.addView(row);}
    }
    private void open(File f){if(!useSwitch.isChecked()){say("Turn USE SAVED CONTENT on first.");return;}try{Uri u=FileProvider.getUriForFile(this,getPackageName()+".provider",f);Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(u,"*/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Open saved file"));}catch(Exception e){say("No compatible app found to open this file.");}}
    private String size(long n){if(n<1024)return n+" B";if(n<1048576)return String.format(java.util.Locale.US,"%.1f KB",n/1024d);if(n<1073741824)return String.format(java.util.Locale.US,"%.2f MB",n/1048576d);return String.format(java.util.Locale.US,"%.2f GB",n/1073741824d);}
    @Override protected void onDestroy(){releasePlayer();if(activeArchiver!=null)activeArchiver.cancel();worker.shutdown();super.onDestroy();}
}