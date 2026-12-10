package com.linkdelivery.app.api;

import com.linkdelivery.app.api.models.Alert;
import com.linkdelivery.app.api.models.Delivery;
import com.linkdelivery.app.api.models.LoginRequest;
import com.linkdelivery.app.api.models.LoginResponse;
import com.linkdelivery.app.api.models.Message;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.QueryMap;

public interface ApiService {
    @POST("api/auth/login")
    Call<LoginResponse> login(@Body LoginRequest request);

    @GET("api/dashboard/by-deliverer")
    Call<Map<String, Object>> getDashboardByDeliverer(@Header("Authorization") String token);
    @GET("api/dashboard/deliverers")
    Call<List<Map<String, Object>>> getDeliverers(@Header("Authorization") String token);
    @GET("api/dashboard/by-client")
    Call<List<Map<String, Object>>> getDashboardByClient(@Header("Authorization") String token);

    @GET("api/auth/controller")
    Call<Map<String, Object>> getController(@Header("Authorization") String token);
    @GET("api/deliveries/today")
    Call<List<Delivery>> getDeliveriesToday(@Header("Authorization") String token);

    @GET("api/deliveries/search")
    Call<List<Delivery>> searchDeliveries(
            @Header("Authorization") String token,
            @QueryMap Map<String, String> filters
    );

    @GET("api/deliveries/{id}")
    Call<Delivery> getDeliveryDetail(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    @GET("api/alerts/user/{userId}")
    Call<List<Alert>> getAlertsOfUser(
            @Header("Authorization") String token,
            @Path("userId") int userId
    );
    @GET("api/alerts/mine")
    Call<List<Alert>> getMyAlerts(@Header("Authorization") String token);
    @POST("api/auth/change-password")
    Call<Map<String, Object>> changePassword(
            @Header("Authorization") String token,
            @Body Map<String, String> body
    );

    @GET("api/deliveries/driver/tour")
    Call<Map<String, Object>> getDriverTour(@Header("Authorization") String token);

    @PATCH("api/deliveries/{id}/status")
    Call<Map<String, Object>> updateDeliveryStatus(
            @Header("Authorization") String token,
            @Path("id") int id,
            @Body Map<String, String> body
    );

    @POST("api/deliveries/sync-delivered")
    Call<Map<String, Object>> syncDelivered(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    @GET("api/alerts")
    Call<List<Alert>> getAlerts(@Header("Authorization") String token);

    @POST("api/alerts")
    Call<Map<String, Object>> sendAlert(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    @PATCH("api/alerts/{id}/resolve")
    Call<Map<String, Object>> resolveAlert(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    @GET("api/messages/conversations")
    Call<List<Map<String, Object>>> getConversations(@Header("Authorization") String token);

    @GET("api/messages/{userId}")
    Call<List<Message>> getMessages(
            @Header("Authorization") String token,
            @Path("userId") int userId
    );

    @POST("api/messages")
    Call<Message> sendMessage(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );
}
