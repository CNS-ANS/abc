package com.studyflow;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONObject;
public class TimerService extends Service{
 SharedPreferences p; boolean run; long start,acc;
 public IBinder onBind(Intent i){return null;}
 String mode(){return p.getString("mode","pomo");}
 long dur(){
  if(mode().equals("watch"))return 0;
  if(mode().equals("timer"))return p.getInt("t",30)*60000L;
  if(p.getInt("phase",0)==0)return p.getInt("f",25)*60000L;
  return (p.getInt("round",0)%4==0?p.getInt("l",15):p.getInt("s",5))*60000L;
 }
 public int onStartCommand(Intent i,int flags,int id){
  p=getSharedPreferences("s",0);
  String c=i==null||i.getAction()==null?"sync":i.getAction();
  run=p.getBoolean("run",false);start=p.getLong("start",0);acc=p.getLong("acc",0);
  long now=System.currentTimeMillis(),d=dur();
  if(run&&d>0&&acc+now-start>=d)finish(start+d-acc);
  else if(c.equals("toggle")){if(run)pause(now);else{run=true;start=now;}}
  else if(c.equals("reset")){if(run)pause(now);acc=0;}
  else if(c.equals("skip")){if(run)pause(now);acc=0;if(mode().equals("pomo"))p.edit().putInt("phase",1-p.getInt("phase",0)).apply();}
  else if(c.equals("mode")){if(run)pause(now);acc=0;p.edit().putString("mode",i.getStringExtra("a")).putInt("phase",0).apply();}
  save();alarm();
  if(Build.VERSION.SDK_INT>=34)startForeground(1,note(),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
  else startForeground(1,note());
  if(!run&&acc==0){stopForeground(true);stopSelf();}
  return START_STICKY;
 }
 void save(){p.edit().putBoolean("run",run).putLong("start",start).putLong("acc",acc).putLong("dur",dur()).apply();}
 void pause(long now){bank(start,now);acc+=now-start;run=false;}
 // saves study time per day, splitting at midnight
 void bank(long a,long b){
  if(mode().equals("pomo")&&p.getInt("phase",0)==1)return;
  try{
   JSONObject h=new JSONObject(p.getString("hist","{}"));
   while(a<b){
    Calendar m=Calendar.getInstance();m.setTimeInMillis(a);
    String key=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(m.getTime());
    m.set(Calendar.HOUR_OF_DAY,0);m.set(Calendar.MINUTE,0);m.set(Calendar.SECOND,0);m.set(Calendar.MILLISECOND,0);m.add(Calendar.DATE,1);
    long e=Math.min(b,m.getTimeInMillis());
    h.put(key,h.optLong(key)+e-a);a=e;
   }
   p.edit().putString("hist",h.toString()).apply();
  }catch(Exception ignored){}
 }
 void finish(long end){
  bank(start,end);run=false;acc=0;
  String msg="Timer complete";
  if(mode().equals("pomo")){
   int ph=p.getInt("phase",0),r=p.getInt("round",0)+(ph==0?1:0);
   msg=ph==0?"Focus done. Take a break.":"Break over. Back to focus.";
   p.edit().putInt("phase",1-ph).putInt("round",r).apply();
  }
  p.edit().putString("msg",msg).apply();
  alertUser(msg);
 }
 Notification.Builder builder(String ch,int importance){
  if(Build.VERSION.SDK_INT<26)return new Notification.Builder(this);
  NotificationChannel n=new NotificationChannel(ch,ch.equals("run")?"Running timer":"Timer finished",importance);
  if(ch.equals("alert")){
   n.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
   n.enableVibration(true);n.setVibrationPattern(new long[]{0,400,200,400,200,600});
  }
  getSystemService(NotificationManager.class).createNotificationChannel(n);
  return new Notification.Builder(this,ch);
 }
 PendingIntent open(){return PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);}
 void alertUser(String msg){
  Notification.Builder b=builder("alert",4).setSmallIcon(R.drawable.ic).setContentTitle("StudyFlow").setContentText(msg).setContentIntent(open()).setAutoCancel(true);
  if(Build.VERSION.SDK_INT<26)b.setPriority(1).setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)).setVibrate(new long[]{0,400,200,400});
  getSystemService(NotificationManager.class).notify(2,b.build());
 }
 PendingIntent cmd(String c,int n){
  Intent i=new Intent(this,TimerService.class).setAction(c);
  if(Build.VERSION.SDK_INT>=26)return PendingIntent.getForegroundService(this,n,i,PendingIntent.FLAG_IMMUTABLE);
  return PendingIntent.getService(this,n,i,PendingIntent.FLAG_IMMUTABLE);
 }
 void alarm(){
  AlarmManager am=getSystemService(AlarmManager.class);PendingIntent pi=cmd("sync",9);am.cancel(pi);
  if(run&&dur()>0)am.setAlarmClock(new AlarmManager.AlarmClockInfo(start+dur()-acc,open()),pi);
 }
 Notification note(){
  RemoteViews v=new RemoteViews(getPackageName(),R.layout.notif);
  long d=dur(),el=acc+(run?System.currentTimeMillis()-start:0),real=SystemClock.elapsedRealtime();
  v.setChronometerCountDown(R.id.time,d>0);
  v.setChronometer(R.id.time,d>0?real+d-el:real-el,null,run);
  v.setTextViewText(R.id.title,mode().equals("watch")?"Stopwatch":mode().equals("timer")?"Timer":p.getInt("phase",0)==0?"Pomodoro focus":"Pomodoro break");
  v.setTextViewText(R.id.toggle,run?"❚❚":"▶");
  v.setOnClickPendingIntent(R.id.toggle,cmd("toggle",1));
  v.setOnClickPendingIntent(R.id.skip,cmd("skip",2));
  v.setOnClickPendingIntent(R.id.reset,cmd("reset",3));
  return builder("run",2).setSmallIcon(R.drawable.ic).setCustomContentView(v).setStyle(new Notification.DecoratedCustomViewStyle()).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open()).build();
 }
}
