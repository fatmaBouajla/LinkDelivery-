package com.linkdelivery.app.db.entities;

import androidx.room.Entity;
import androidx.room.PrimaryKey;
import androidx.room.ColumnInfo;

@Entity(tableName = "deliveries")
public class DeliveryEntity {
    @PrimaryKey
    @ColumnInfo(name = "delivery_id")
    public int deliveryId;

    @ColumnInfo(name = "order_number")
    public String orderNumber;

    @ColumnInfo(name = "status")
    public String status;

    @ColumnInfo(name = "failure_reason")
    public String failureReason;

    @ColumnInfo(name = "amount")
    public double amount;

    @ColumnInfo(name = "payment_method")
    public String paymentMethod;

    @ColumnInfo(name = "nb_articles")
    public int nbArticles;

    @ColumnInfo(name = "delivery_address")
    public String deliveryAddress;

    @ColumnInfo(name = "delivery_city")
    public String deliveryCity;

    @ColumnInfo(name = "stop_order")
    public int stopOrder;

    @ColumnInfo(name = "client_name")
    public String clientName;

    @ColumnInfo(name = "client_phone")
    public String clientPhone;

    @ColumnInfo(name = "latitude")
    public double latitude;

    @ColumnInfo(name = "longitude")
    public double longitude;

    @ColumnInfo(name = "synced")
    public int synced;

    @ColumnInfo(name = "delivered_at")
    public String deliveredAt;
}
