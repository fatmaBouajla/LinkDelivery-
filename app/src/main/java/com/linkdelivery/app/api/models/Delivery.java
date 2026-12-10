package com.linkdelivery.app.api.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class Delivery {
    @SerializedName("delivery_id")      public int         deliveryId;
    @SerializedName("order_number")     public String      orderNumber;
    @SerializedName("status")           public String      status;
    @SerializedName("failure_reason")   public String      failureReason;
    @SerializedName("amount")           public double      amount;
    @SerializedName("payment_method")   public String      paymentMethod;
    @SerializedName("nb_articles")      public int         nbArticles;
    @SerializedName("delivery_address") public String      deliveryAddress;
    @SerializedName("delivery_city")    public String      deliveryCity;
    @SerializedName("stop_order")       public int         stopOrder;
    @SerializedName("latitude")         public double      latitude;
    @SerializedName("longitude")        public double      longitude;
    @SerializedName("client_name")      public String      clientName;
    @SerializedName("client_phone")     public String      clientPhone;
    @SerializedName("deliverer_name")   public String      delivererName;
    @SerializedName("deliverer_id")     public int         delivererId;
    @SerializedName("client")           public ClientInfo  client;
    @SerializedName("deliverer")        public DelivererInfo deliverer;
    @SerializedName("items")            public List<OrderItem> items;
    public char[] scheduledDate;

    public static class ClientInfo {
        @SerializedName("name")  public String name;
        @SerializedName("phone") public String phone;
    }

    public static class DelivererInfo {
        @SerializedName("user_id") public int    userId;
        @SerializedName("name")    public String name;
        @SerializedName("phone")   public String phone;
    }
}
