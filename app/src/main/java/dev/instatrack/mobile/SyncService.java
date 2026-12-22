package dev.instatrack.mobile;
import android.app.*;
import android.content.*;
import android.os.*;
public class SyncService extends Service {
    static SyncService active;
    static final int ID=51;
    static PendingIntent open(Context c){
        return PendingIntent.getActivity(c,1,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
    }
    static Notification.Builder notice(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("tracking","Follower sync",NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(c,"tracking").setSmallIcon(R.drawable.refresh).setContentIntent(open(c)).setOnlyAlertOnce(true);
    }
    static void update(String text,int progress){
        if(active!=null)active.getSystemService(NotificationManager.class).notify(ID,notice(active).setContentTitle("InstaTrack • Syncing").setContentText(text).setOngoing(true).setProgress(100,progress,progress<0).build());
    }
    public void onCreate(){
        super.onCreate();
        startForeground(ID,notice(this).setContentTitle("InstaTrack").setContentText("Preparing sync").setOngoing(true).build());
        active=this;
    }
    public int onStartCommand(Intent intent,int flags,int id){return START_NOT_STICKY;}
    public void onTimeout(int startId,int type){stopSelf();}
    public void onDestroy(){active=null;super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
