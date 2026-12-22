package dev.instatrack.mobile;
import android.app.*;
import android.app.job.*;
import android.content.*;
public class Reminder extends JobService {
    static void set(Context c,boolean enabled){
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(!enabled){jobs.cancel(72);return;}
        jobs.schedule(new JobInfo.Builder(72,new ComponentName(c,Reminder.class)).setPeriodic(86400000L).build());
    }
    public boolean onStartJob(JobParameters p){
        if(SyncService.active==null&&getSystemService(NotificationManager.class).areNotificationsEnabled()){
            getSystemService(NotificationManager.class).notify(72,SyncService.notice(this).setSmallIcon(R.drawable.bell).setContentTitle("Check your followers").setContentText("Open InstaTrack to run your next sync.").setAutoCancel(true).build());
        }
        return false;
    }
    public boolean onStopJob(JobParameters p){return false;}
}
