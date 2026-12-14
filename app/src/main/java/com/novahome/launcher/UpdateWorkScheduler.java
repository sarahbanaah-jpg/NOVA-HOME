package com.novahome.launcher;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Schedules automatic update checks:
 * - one immediate (or near-immediate) background check after install / boot / open
 * - repeating checks about every 6 hours while the device has network
 */
public final class UpdateWorkScheduler {
    private static final String PERIODIC_WORK = "grimy_movies_periodic_update_check";
    private static final String ONCE_WORK = "grimy_movies_once_update_check";

    private UpdateWorkScheduler() { }

    public static void schedule(Context context) {
        Context app = context.getApplicationContext();
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        // Periodic: ~6 hours (Android may flex this for battery)
        PeriodicWorkRequest periodic = new PeriodicWorkRequest.Builder(
                UpdateCheckWorker.class, 6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(
                        androidx.work.BackoffPolicy.EXPONENTIAL,
                        15, TimeUnit.MINUTES)
                .build();

        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodic);

        // One-shot soon after schedule so a check runs even if the app is closed quickly
        OneTimeWorkRequest once = new OneTimeWorkRequest.Builder(UpdateCheckWorker.class)
                .setConstraints(constraints)
                .setInitialDelay(2, TimeUnit.MINUTES)
                .build();

        WorkManager.getInstance(app).enqueueUniqueWork(
                ONCE_WORK,
                ExistingWorkPolicy.KEEP,
                once);
    }

    /** Force a background check soon (e.g. after boot). */
    public static void scheduleSoon(Context context) {
        Context app = context.getApplicationContext();
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest once = new OneTimeWorkRequest.Builder(UpdateCheckWorker.class)
                .setConstraints(constraints)
                .setInitialDelay(30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(app).enqueueUniqueWork(
                ONCE_WORK,
                ExistingWorkPolicy.REPLACE,
                once);
    }
}
