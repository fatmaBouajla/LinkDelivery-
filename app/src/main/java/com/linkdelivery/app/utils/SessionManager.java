package com.linkdelivery.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private static final String PREF_NAME   = "LinkDeliverySession";
    private static final String KEY_TOKEN   = "token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USERNAME= "username";
    private static final String KEY_NAME    = "full_name";
    private static final String KEY_ROLE    = "role";
    private static final String KEY_PHONE   = "phone";

    private final SharedPreferences prefs;
    private final SharedPreferences.Editor editor;

    public SessionManager(Context context) {
        prefs  = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = prefs.edit();
    }

    public void saveSession(String token, int userId, String username,
                            String fullName, String role, String phone) {
        editor.putString(KEY_TOKEN,    token);
        editor.putInt   (KEY_USER_ID,  userId);
        editor.putString(KEY_USERNAME, username);
        editor.putString(KEY_NAME,     fullName);
        editor.putString(KEY_ROLE,     role);
        editor.putString(KEY_PHONE,    phone);
        editor.apply();
    }

    public String  getToken()    { return prefs.getString(KEY_TOKEN,    null); }
    public int     getUserId()   { return prefs.getInt   (KEY_USER_ID,  -1);  }
    public String  getUsername() { return prefs.getString(KEY_USERNAME, null); }
    public String  getFullName() { return prefs.getString(KEY_NAME,     null); }
    public String  getRole()     { return prefs.getString(KEY_ROLE,     null); }
    public String  getPhone()    { return prefs.getString(KEY_PHONE,    null); }
    public boolean isLoggedIn() {
        String token = getToken();
        return token != null && !token.isEmpty();
    }
    public boolean isController() { return "CONTROLLER".equals(getRole()); }
    public boolean isDriver()     { return "DELIVERER".equals(getRole());  }

    public void logout() { editor.clear(); editor.apply(); }
    public void clearAll() {
        editor.clear();
        editor.commit();
    }
}
