package com.linkdelivery.app.ui.controller;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.linkdelivery.app.R;
import com.linkdelivery.app.databinding.ActivityControllerMainBinding;
import com.linkdelivery.app.ui.auth.LoginActivity;
import com.linkdelivery.app.utils.SessionManager;

public class ControllerMainActivity extends AppCompatActivity {
    ActivityControllerMainBinding binding;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = new SessionManager(this);

        if (!session.isLoggedIn() || !session.isController()) {
            session.logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        binding = ActivityControllerMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            loadFragment(new DashboardFragment());
            binding.bottomNav.setSelectedItemId(R.id.nav_dashboard);
        }

        binding.bottomNav.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();

            if (id == R.id.nav_dashboard) {
                fragment = new DashboardFragment();
            } else if (id == R.id.nav_deliveries) {
                fragment = new DeliveriesFragment();
            } else if (id == R.id.nav_messages) {
                fragment = new MessagesFragment();
            } else if (id == R.id.nav_profile) {
                fragment = new ProfileControllerFragment();
            } else {
                return false;
            }

            loadFragment(fragment);
            return true;
        });
    }

    public void loadFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    public void logout() {
        session.logout();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
