package com.linkdelivery.app.ui.driver;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.linkdelivery.app.R;
import com.linkdelivery.app.databinding.ActivityDriverMainBinding;
import com.linkdelivery.app.ui.auth.LoginActivity;
import com.linkdelivery.app.utils.SessionManager;

import java.util.Calendar;

public class DriverMainActivity extends AppCompatActivity {
    private ActivityDriverMainBinding binding;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = new SessionManager(this);

        if (!session.isLoggedIn() || !session.isDriver()) {
            session.logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        scheduleSyncWorker();
        binding = ActivityDriverMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            loadFragment(new TourFragment());
            binding.bottomNavDriver.setSelectedItemId(R.id.nav_driver_deliveries);
        }

        binding.bottomNavDriver.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();

            if (id == R.id.nav_driver_deliveries) {
                fragment = new TourFragment();
            } else if (id == R.id.nav_driver_messages) {
                fragment = new DriverMessagesFragment();
            } else if (id == R.id.nav_driver_profile) {
                fragment = new DriverProfileFragment();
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
                .replace(R.id.fragmentContainerDriver, fragment)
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
    private void scheduleSyncWorker() {
        Calendar target = Calendar.getInstance();
        target.set(Calendar.HOUR_OF_DAY, 23);
        target.set(Calendar.MINUTE, 59);
        target.set(Calendar.SECOND, 0);

        long now   = System.currentTimeMillis();
        long delay = target.getTimeInMillis() - now;
        if (delay < 0) delay += 24 * 60 * 60 * 1000;

        androidx.work.OneTimeWorkRequest syncRequest =
                new androidx.work.OneTimeWorkRequest.Builder(
                        com.linkdelivery.app.workers.SyncWorker.class)
                        .setInitialDelay(delay,
                                java.util.concurrent.TimeUnit.MILLISECONDS)
                        .build();

        androidx.work.WorkManager.getInstance(this)
                .enqueueUniqueWork(
                        "sync_delivered",
                        androidx.work.ExistingWorkPolicy.REPLACE,
                        syncRequest);
    }
}
