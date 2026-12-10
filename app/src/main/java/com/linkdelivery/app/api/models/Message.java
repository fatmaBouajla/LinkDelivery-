package com.linkdelivery.app.api.models;

import com.google.gson.annotations.SerializedName;

public class Message {
    @SerializedName("message_id")  public int     messageId;
    @SerializedName("sender_id")   public int     senderId;
    @SerializedName("receiver_id") public int     receiverId;
    @SerializedName("content")     public String  content;
    @SerializedName("is_read")     public int     isRead;
    @SerializedName("sent_at")     public String  sentAt;
    @SerializedName("is_mine")     public boolean isMine;
}
