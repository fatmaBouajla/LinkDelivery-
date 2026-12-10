package com.linkdelivery.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.api.models.LoginRequest;
import com.linkdelivery.app.api.models.LoginResponse;
import com.linkdelivery.app.databinding.ActivityLoginBinding;
import com.linkdelivery.app.ui.controller.ControllerMainActivity;
import com.linkdelivery.app.ui.driver.DriverMainActivity;
import com.linkdelivery.app.utils.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {
    private ActivityLoginBinding binding;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = new SessionManager(this);
        session.logout();

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnLogin.setOnClickListener(v -> attemptLogin());
        binding.tvForgotPassword.setOnClickListener(v ->
                Toast.makeText(this, "Contactez votre administrateur",
                        Toast.LENGTH_SHORT).show());
    }

    private void attemptLogin() {
        String username = binding.etUsername.getText().toString().trim();
        String password = binding.etPassword.getText().toString().trim();

        if (username.isEmpty()) {
            binding.etUsername.setError("Identifiant requis");
            return;
        }
        if (password.isEmpty()) {
            binding.etPassword.setError("Mot de passe requis");
            return;
        }

        showLoading(true);
        binding.tvError.setVisibility(View.GONE);

        ApiClient.getService().login(new LoginRequest(username, password))
                .enqueue(new Callback<LoginResponse>() {
                    @Override
                    public void onResponse(Call<LoginResponse> call,
                                           Response<LoginResponse> response) {
                        showLoading(false);
                        if (response.isSuccessful() && response.body() != null) {
                            LoginResponse body = response.body();
                            session.saveSession(
                                    body.token,
                                    body.user.userId,
                                    body.user.username,
                                    body.user.fullName,
                                    body.user.role,
                                    body.user.phone != null ? body.user.phone : ""
                            );
                            redirectByRole();
                        } else {
                            showError("Identifiants incorrects");
                        }
                    }

                    @Override
                    public void onFailure(Call<LoginResponse> call, Throwable t) {
                        showLoading(false);
                        showError("Erreur réseau : " + t.getMessage());
                    }
                });
    }

    private void redirectByRole() {
        Intent intent;
        if (session.isController()) {
            intent = new Intent(this, ControllerMainActivity.class);
        } else {
            intent = new Intent(this, DriverMainActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showLoading(boolean show) {
        binding.progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.btnLogin.setEnabled(!show);
    }

    private void showError(String msg) {
        binding.tvError.setText(msg);
        binding.tvError.setVisibility(View.VISIBLE);
    }
}
