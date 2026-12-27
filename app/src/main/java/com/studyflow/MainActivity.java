package com.studyflow;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import org.json.JSONObject;
public class MainActivity extends Activity{
 WebView w;
 protected void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(128); // screen stays on while app is open
  w=new WebView(this);
  w.getSettings().setJavaScriptEnabled(true);
  w.getSettings().setDomStorageEnabled(true);
  w.addJavascriptInterface(this,"A");
  w.loadUrl("file:///android_asset/index.html");
  setContentView(w);
  if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
 }
 SharedPreferences p(){return getSharedPreferences("s",0);}
 @JavascriptInterface public String state(){return new JSONObject(p().getAll()).toString();}
 @JavascriptInterface public void act(String c,String a){
  Intent i=new Intent(this,TimerService.class).setAction(c).putExtra("a",a);
  if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
 }
 @JavascriptInterface public void set(String k,int v){p().edit().putInt(k,v).apply();}
 @JavascriptInterface public void ack(){p().edit().remove("msg").apply();}
 @JavascriptInterface public void buzz(int ms){((Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(ms);}
 @JavascriptInterface public void battery(){startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}
 @JavascriptInterface public void zen(final boolean on){runOnUiThread(()->getWindow().getDecorView().setSystemUiVisibility(on?5894:0));}
 protected void onResume(){super.onResume();w.onResume();if(p().getBoolean("run",false))act("sync","");}
 protected void onPause(){w.onPause();super.onPause();}
}
