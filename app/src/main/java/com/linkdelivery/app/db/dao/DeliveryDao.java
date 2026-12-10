package com.linkdelivery.app.db.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.linkdelivery.app.db.entities.DeliveryEntity;
import java.util.List;

@Dao
public interface DeliveryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<DeliveryEntity> deliveries);

    @Update
    void update(DeliveryEntity delivery);

    @Query("SELECT * FROM deliveries ORDER BY stop_order ASC")
    List<DeliveryEntity> getAll();

    @Query("SELECT * FROM deliveries WHERE delivery_id = :id")
    DeliveryEntity getById(int id);

    @Query("SELECT * FROM deliveries WHERE status != 'DELIVERED' ORDER BY stop_order ASC")
    List<DeliveryEntity> getPending();

    @Query("SELECT * FROM deliveries WHERE status = 'DELIVERED' AND synced = 0")
    List<DeliveryEntity> getUnsynced();

    @Query("UPDATE deliveries SET status = :status, failure_reason = :reason WHERE delivery_id = :id")
    void updateStatus(int id, String status, String reason);

    @Query("UPDATE deliveries SET synced = 1 WHERE delivery_id = :id")
    void markSynced(int id);

    @Query("DELETE FROM deliveries")
    void deleteAll();

    @Query("SELECT COUNT(*) FROM deliveries")
    int count();

    @Query("SELECT COUNT(*) FROM deliveries WHERE status = 'DELIVERED'")
    int countDelivered();

    @Query("SELECT COUNT(*) FROM deliveries WHERE status = 'FAILED'")
    int countFailed();

    @Query("SELECT COUNT(*) FROM deliveries WHERE status = 'PENDING'")
    int countPending();
}
