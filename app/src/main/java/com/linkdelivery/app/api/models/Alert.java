package com.linkdelivery.app.api.models;

import com.google.gson.annotations.SerializedName;

public class Alert {
    @SerializedName("alert_id")      public int    alertId;
    @SerializedName("alert_type")    public String alertType;
    @SerializedName("description")   public String description;
    @SerializedName("location_name") public String locationName;
    @SerializedName("is_resolved")   public int    isResolved;
    @SerializedName("sent_at")       public String sentAt;
    @SerializedName("order_number")  public String orderNumber;
    public int deliveryId;

    public boolean isResolved() { return isResolved == 1; }
}
