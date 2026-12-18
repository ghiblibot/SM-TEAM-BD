package com.smteam.datavault;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.*;
import android.content.*;
import android.net.Uri;
import android.text.TextUtils;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private Switch saveSwitch, useSwitch;
    private EditText urlInput;
    private LinearLayout fileList;
    private TextView status, total;
    private File vault;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private android.content.SharedPreferences prefs;
    private final int bg=Color.rgb(8,13,27), panel=Color.rgb(20,29,49), cyan=Color.rgb(76,211,255), white=Color.WHITE;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        vault=new File(getFilesDir(),"vault"); if(!vault.exists()) vault.mkdirs();
        prefs=getSharedPreferences("settings",MODE_PRIVATE);
        buildUi(); refreshFiles();
    }
    private TextView label(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    private LinearLayout card() {
        LinearLayout c=new LinearLayout(this); c.setOrientation(1); c.setPadding(18,16,18,16); c.setBackgroundColor(panel);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,9,0,9); c.setLayoutParams(p); return c;
    }
    private void buildUi() {
        ScrollView sc=new ScrollView(this); sc.setBackgroundColor(bg);
        LinearLayout page=new LinearLayout(this); page.setOrientation(1); page.setPadding(20,28,20,24); sc.addView(page); setContentView(sc);
        page.addView(label("SM DataVault",29,cyan,true));
        TextView sub=label("YOUR PRIVATE OFFLINE FILE VAULT",11,Color.LTGRAY,true); sub.setPadding(0,4,0,16); page.addView(sub);
        LinearLayout bal=card(); bal.addView(label("SAVED CONTENT",12,Color.LTGRAY,true));
        total=label("0 MB",34,cyan,true); total.setPadding(0,7,0,2); bal.addView(total);
        bal.addView(label("Files stored privately on this phone",12,Color.LTGRAY,false)); page.addView(bal);
        LinearLayout toggles=card(); toggles.addView(label("CONTROLS",15,white,true));
        saveSwitch=new Switch(this); saveSwitch.setText("SAVE INTERNET"); saveSwitch.setTextColor(white);
        saveSwitch.setChecked(prefs.getBoolean("save",false)); saveSwitch.setPadding(0,12,0,8);
        saveSwitch.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("save",on).apply(); say(on?"Saving enabled. Paste a direct HTTPS file link below.":"Saving disabled.");});
        toggles.addView(saveSwitch);
        useSwitch=new Switch(this); useSwitch.setText("USE SAVED CONTENT"); useSwitch.setTextColor(white);
        useSwitch.setChecked(prefs.getBoolean("use",false)); useSwitch.setPadding(0,8,0,4);
        useSwitch.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("use",on).apply(); say(on?"Use mode enabled. Saved files can be opened.":"Use mode disabled."); refreshFiles();});
        toggles.addView(useSwitch); page.addView(toggles);
        LinearLayout saver=card(); saver.addView(label("SAVE A FILE",15,white,true));
        TextView help=label("Paste a direct HTTPS download link. This saves that file locally; it does not bank arbitrary Wi-Fi megabytes.",12,Color.LTGRAY,false);
        help.setPadding(0,7,0,10); saver.addView(help);
        urlInput=new EditText(this); urlInput.setSingleLine(true); urlInput.setHint("https://example.com/file.pdf");
        urlInput.setTextColor(white); urlInput.setHintTextColor(Color.GRAY); urlInput.setBackgroundColor(Color.rgb(35,46,68)); saver.addView(urlInput);
        Button save=new Button(this); save.setText("SAVE FILE"); save.setOnClickListener(v->download()); saver.addView(save); page.addView(saver);
        LinearLayout saved=card(); saved.addView(label("MY SAVED FILES",15,white,true));
        fileList=new LinearLayout(this); fileList.setOrientation(1); saved.addView(fileList); page.addView(saved);
        status=label("Ready. Turn SAVE INTERNET on to save a file.",12,cyan,false); status.setPadding(4,12,4,8); page.addView(status);
        TextView note=label("Offline only: saved files open without Wi-Fi or mobile data. Live websites, streaming, or turning saved files into SIM data are not possible without an active internet connection.",11,Color.LTGRAY,false);
        note.setPadding(4,10,4,16); page.addView(note);
    }
    private void say(String s){runOnUiThread(()->status.setText(s));}
    private void download() {
        if(!saveSwitch.isChecked()){say("Turn SAVE INTERNET on first.");return;}
        String link=urlInput.getText().toString().trim();
        if(TextUtils.isEmpty(link)){say("Enter a direct HTTPS file link.");return;}
        Uri u=Uri.parse(link);
        if(!"https".equalsIgnoreCase(u.getScheme())||TextUtils.isEmpty(u.getHost())){say("Only valid HTTPS links are accepted.");return;}
        say("Downloading file…");
        worker.execute(()->{
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(link).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setInstanceFollowRedirects(true); c.connect();
                int code=c.getResponseCode(); if(code<200||code>=300)throw new IOException("HTTP "+code);
                String n=new URL(link).getPath(); n=n.substring(n.lastIndexOf('/')+1);
                if(n.isEmpty()||n.length()>90)n="saved_"+System.currentTimeMillis(); n=n.replaceAll("[^A-Za-z0-9._-]","_");
                File out=new File(vault,System.currentTimeMillis()+"_"+n);
                try(InputStream in=c.getInputStream(); FileOutputStream o=new FileOutputStream(out)){
                    byte[] b=new byte[8192]; int k; long count=0;
                    while((k=in.read(b))!=-1){count+=k;if(count>100L*1024*1024)throw new IOException("File exceeds 100 MB limit");o.write(b,0,k);}
                }
                say("Saved successfully: "+n); runOnUiThread(this::refreshFiles);
            }catch(Exception e){say("Save failed: "+e.getMessage());}finally{if(c!=null)c.disconnect();}
        });
    }
    private void refreshFiles(){
        if(fileList==null)return; fileList.removeAllViews(); File[] fs=vault.listFiles(); long sum=0;
        if(fs!=null)for(File f:fs)if(f.isFile())sum+=f.length(); total.setText(size(sum));
        if(fs==null||fs.length==0){fileList.addView(label("No files saved yet.",13,Color.LTGRAY,false));return;}
        for(File f:fs){if(!f.isFile())continue;
            LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0,8,0,8);
            TextView nm=label(f.getName()+"\n"+size(f.length()),11,white,false); nm.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1)); row.addView(nm);
            Button open=new Button(this); open.setText("OPEN"); open.setEnabled(useSwitch!=null&&useSwitch.isChecked()); open.setOnClickListener(v->open(f)); row.addView(open);
            Button del=new Button(this); del.setText("DELETE"); del.setOnClickListener(v->{f.delete();refreshFiles();say("Deleted from this phone.");}); row.addView(del);
            fileList.addView(row);
        }
    }
    private void open(File f){
        if(!useSwitch.isChecked()){say("Turn USE SAVED CONTENT on first.");return;}
        try{Uri u=FileProvider.getUriForFile(this,getPackageName()+".provider",f); Intent i=new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u,"*/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Open saved file"));
        }catch(Exception e){say("No compatible app found to open this file.");}
    }
    private String size(long n){if(n<1024)return n+" B";if(n<1048576)return String.format(java.util.Locale.US,"%.1f KB",n/1024d);
        if(n<1073741824)return String.format(java.util.Locale.US,"%.2f MB",n/1048576d);return String.format(java.util.Locale.US,"%.2f GB",n/1073741824d);}
    @Override protected void onDestroy(){super.onDestroy();worker.shutdown();}
}
