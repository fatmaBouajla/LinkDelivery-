package com.linkdelivery.app.api.models;

import com.google.gson.annotations.SerializedName;

public class UserInfo {
    @SerializedName("user_id")   public int    userId;
    @SerializedName("username")  public String username;
    @SerializedName("full_name") public String fullName;
    @SerializedName("role")      public String role;
    @SerializedName("phone")     public String phone;
}
