package com.linkdelivery.app.api.models;

import com.google.gson.annotations.SerializedName;

public class OrderItem {
    @SerializedName("item_id")    public int    itemId;
    @SerializedName("label")      public String label;
    @SerializedName("reference")  public String reference;
    @SerializedName("quantity")   public int    quantity;
    @SerializedName("unit_price") public double unitPrice;
}
