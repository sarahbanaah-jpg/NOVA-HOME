package com.novahome.launcher;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;

public final class UpdateJobScheduler {
    private static final int JOB_ID = 7703;
    private static final long CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L;

    private UpdateJobScheduler() { }

    public static void schedule(Context context) {
        ComponentName service = new ComponentName(context, UpdateCheckJobService.class);
        JobInfo request = new JobInfo.Builder(JOB_ID, service)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .setPeriodic(CHECK_INTERVAL_MS)
            .build();

        JobScheduler scheduler =
            (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) scheduler.schedule(request);
    }
}
