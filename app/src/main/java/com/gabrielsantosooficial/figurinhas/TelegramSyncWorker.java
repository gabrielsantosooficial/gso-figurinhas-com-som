package com.gabrielsantosooficial.figurinhas;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

/** Verificação periódica do catálogo Telegram, inclusive com o app fechado. */
public class TelegramSyncWorker extends Worker {
    private static final String UNIQUE_WORK = "gso_telegram_catalog_periodic_sync";

    public TelegramSyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            TelegramCatalog.sync(getApplicationContext());
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    static void schedule(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                TelegramSyncWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build();
        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniquePeriodicWork(UNIQUE_WORK,
                        ExistingPeriodicWorkPolicy.KEEP, request);
    }
}
