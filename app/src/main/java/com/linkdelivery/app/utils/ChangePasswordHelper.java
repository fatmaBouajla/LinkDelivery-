package com.linkdelivery.app.utils;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChangePasswordHelper {
    public static void show(Context context, SessionManager session) {
        View dialogView = LayoutInflater.from(context)
                .inflate(R.layout.dialog_change_password, null);

        EditText etOld     = dialogView.findViewById(R.id.etOldPassword);
        EditText etNew     = dialogView.findViewById(R.id.etNewPassword);
        EditText etConfirm = dialogView.findViewById(R.id.etConfirmPassword);
        TextView tvError   = dialogView.findViewById(R.id.tvPasswordError);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .setPositiveButton("Valider", null)
                .setNegativeButton("Annuler", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {
                        String old     = etOld.getText().toString().trim();
                        String newPass = etNew.getText().toString().trim();
                        String confirm = etConfirm.getText().toString().trim();

                        tvError.setVisibility(View.GONE);

                        if (old.isEmpty() || newPass.isEmpty()
                                || confirm.isEmpty()) {
                            tvError.setText("Tous les champs sont requis");
                            tvError.setVisibility(View.VISIBLE);
                            return;
                        }
                        if (!newPass.equals(confirm)) {
                            tvError.setText(
                                    "Les mots de passe ne correspondent pas");
                            tvError.setVisibility(View.VISIBLE);
                            return;
                        }
                        if (newPass.length() < 6) {
                            tvError.setText("Minimum 6 caractères");
                            tvError.setVisibility(View.VISIBLE);
                            return;
                        }

                        Map<String, String> body = new HashMap<>();
                        body.put("old_password", old);
                        body.put("new_password", newPass);

                        ApiClient.getService()
                                .changePassword(
                                        "Bearer " + session.getToken(), body)
                                .enqueue(new Callback<Map<String, Object>>() {
                                    @Override
                                    public void onResponse(
                                            Call<Map<String, Object>> call,
                                            Response<Map<String, Object>> r) {
                                        if (r.isSuccessful()) {
                                            Toast.makeText(context,
                                                    "✅ Mot de passe changé !",
                                                    Toast.LENGTH_LONG).show();
                                            dialog.dismiss();
                                        } else {
                                            String err = "Erreur";
                                            try {
                                                err = new org.json.JSONObject(
                                                        r.errorBody().string())
                                                        .getString("error");
                                            } catch (Exception ignored) {}
                                            tvError.setText(err);
                                            tvError.setVisibility(View.VISIBLE);
                                        }
                                    }
                                    @Override
                                    public void onFailure(
                                            Call<Map<String, Object>> call,
                                            Throwable t) {
                                        tvError.setText("Erreur réseau");
                                        tvError.setVisibility(View.VISIBLE);
                                    }
                                });
                    });
        });

        dialog.show();
    }
}
