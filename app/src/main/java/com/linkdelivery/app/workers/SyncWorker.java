package com.linkdelivery.app.workers;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.db.AppDatabase;
import com.linkdelivery.app.db.entities.DeliveryEntity;
import com.linkdelivery.app.utils.SessionManager;
import java.text.SimpleDateFormat;
import java.util.*;

public class SyncWorker extends Worker {
    public SyncWorker(@NonNull Context context,
                      @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        AppDatabase db      = AppDatabase.getInstance(getApplicationContext());
        SessionManager session = new SessionManager(getApplicationContext());

        List<DeliveryEntity> unsynced = db.deliveryDao().getUnsynced();
        if (unsynced.isEmpty()) return Result.success();

        List<Map<String, Object>> payload = new ArrayList<>();
        for (DeliveryEntity d : unsynced) {
            Map<String, Object> item = new HashMap<>();
            item.put("delivery_id",  d.deliveryId);
            item.put("delivered_at", d.deliveredAt != null
                    ? d.deliveredAt
                    : new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss",
                    Locale.FRENCH).format(new Date()));
            payload.add(item);
        }

        Map<String, Object> body = new HashMap<>();
        body.put("deliveries", payload);

        try {
            retrofit2.Response<Map<String, Object>> response =
                    ApiClient.getService()
                            .syncDelivered("Bearer " + session.getToken(), body)
                            .execute();

            if (response.isSuccessful()) {
                for (DeliveryEntity d : unsynced) {
                    db.deliveryDao().markSynced(d.deliveryId);
                }
                return Result.success();
            }
        } catch (Exception e) {
            return Result.retry();
        }

        return Result.retry();
    }
}
