package com.linkdelivery.app.ui.driver;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.db.AppDatabase;
import com.linkdelivery.app.db.entities.DeliveryEntity;
import com.linkdelivery.app.utils.SessionManager;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TourFragment extends Fragment {
    private SessionManager session;
    private AppDatabase db;
    private LinearLayout llDeliveries;
    private ProgressBar progress;
    private TextView tvDone, tvTotal, tvPercent;
    private TextView tvPending, tvFailed, tvWaiting;
    private FusedLocationProviderClient fusedLocation;
    private double myLat = 0, myLng = 0;
    private boolean sortNear = true;
    private TextView btnSortNear, btnSortFar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tour, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        session = new SessionManager(requireContext());
        db = AppDatabase.getInstance(requireContext());
        fusedLocation = LocationServices.getFusedLocationProviderClient(requireActivity());

        llDeliveries = view.findViewById(R.id.llTourDeliveries);
        progress = view.findViewById(R.id.progressTour);
        tvDone = view.findViewById(R.id.tvDone);
        tvTotal = view.findViewById(R.id.tvTotal);
        tvPercent = view.findViewById(R.id.tvPercent);
        tvPending = view.findViewById(R.id.tvStatPendingDriver);
        tvFailed = view.findViewById(R.id.tvStatFailedDriver);
        tvWaiting = view.findViewById(R.id.tvStatWaiting);

        String name = session.getFullName();
        ((TextView) view.findViewById(R.id.tvDriverName)).setText(name);
        ((TextView) view.findViewById(R.id.tvDriverAvatar))
                .setText(getInitials(name));

        view.findViewById(R.id.btnMyPosition).setOnClickListener(v -> {
            getMyPosition(true);
        });

        btnSortNear = view.findViewById(R.id.btnSortNear);
        btnSortFar = view.findViewById(R.id.btnSortFar);

        btnSortNear.setOnClickListener(v -> {
            sortNear = true;
            setSortStyle(btnSortNear, btnSortFar);
            renderFromDb();
        });
        btnSortFar.setOnClickListener(v -> {
            sortNear = false;
            setSortStyle(btnSortFar, btnSortNear);
            renderFromDb();
        });

        setSortStyle(btnSortNear, btnSortFar);

        int localCount = db.deliveryDao().count();
        if (localCount > 0) {
            renderFromDb();
        } else {
            syncFromServer();
        }

        getMyPosition(false);
    }

    private void setSortStyle(TextView active, TextView inactive) {
        GradientDrawable bgActive = new GradientDrawable();
        bgActive.setCornerRadius(px(100));
        bgActive.setColor(Color.parseColor("#2C5870"));
        active.setBackground(bgActive);
        active.setTextColor(Color.WHITE);

        GradientDrawable bgInactive = new GradientDrawable();
        bgInactive.setCornerRadius(px(100));
        bgInactive.setColor(Color.parseColor("#F7FAFC"));
        bgInactive.setStroke(px(1), Color.parseColor("#CBD8E0"));
        inactive.setBackground(bgInactive);
        inactive.setTextColor(Color.parseColor("#1B3A52"));
    }

    private void syncFromServer() {
        progress.setVisibility(View.VISIBLE);
        llDeliveries.setVisibility(View.GONE);

        ApiClient.getService()
                .getDriverTour("Bearer " + session.getToken())
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!isAdded()) return;
                        progress.setVisibility(View.GONE);

                        if (!response.isSuccessful() || response.body() == null) {
                            Toast.makeText(requireContext(),
                                    "Erreur chargement tournée", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        Map<String, Object> body = response.body();
                        List<Map<String, Object>> stops =
                                (List<Map<String, Object>>) body.get("stops");

                        if (stops != null) {
                            db.deliveryDao().deleteAll();
                            List<DeliveryEntity> entities = new ArrayList<>();
                            for (Map<String, Object> s : stops) {
                                entities.add(mapToEntity(s));
                            }
                            db.deliveryDao().insertAll(entities);
                        }

                        renderFromDb();
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call,
                                          Throwable t) {
                        if (!isAdded()) return;
                        progress.setVisibility(View.GONE);
                        renderFromDb();
                        Toast.makeText(requireContext(),
                                "Mode hors-ligne", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void renderFromDb() {
        List<DeliveryEntity> all = db.deliveryDao().getAll();
        llDeliveries.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);

        int done = db.deliveryDao().countDelivered();
        int total = all.size();
        int pending = db.deliveryDao().countPending();
        int failed = db.deliveryDao().countFailed();
        int waiting = total - done - pending - failed;

        tvDone.setText(String.valueOf(done));
        tvTotal.setText("/" + total);
        tvPending.setText(String.valueOf(pending));
        tvFailed.setText(String.valueOf(failed));
        tvWaiting.setText(String.valueOf(Math.max(0, waiting)));

        int percent = total > 0 ? (done * 100 / total) : 0;
        tvPercent.setText(percent + "%");

        List<DeliveryEntity> active = new ArrayList<>();
        for (DeliveryEntity d : all) {
            if (!"DELIVERED".equals(d.status)) active.add(d);
        }

        if (myLat != 0 && myLng != 0) {
            active.sort((a, b) -> {
                float[] rA = new float[1], rB = new float[1];
                Location.distanceBetween(myLat, myLng,
                        a.latitude, a.longitude, rA);
                Location.distanceBetween(myLat, myLng,
                        b.latitude, b.longitude, rB);
                return sortNear
                        ? Float.compare(rA[0], rB[0])
                        : Float.compare(rB[0], rA[0]);
            });
        }

        llDeliveries.removeAllViews();
        for (DeliveryEntity d : active) {
            llDeliveries.addView(buildDeliveryCard(d));
        }
    }

    private View buildDeliveryCard(DeliveryEntity d) {
        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(14), px(14), px(14), px(14));
        card.setBackgroundResource(R.drawable.card_bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, px(10));
        card.setLayoutParams(lp);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hP.setMargins(0, 0, 0, px(8));
        header.setLayoutParams(hP);

        TextView tvNum = new TextView(requireContext());
        tvNum.setText(d.orderNumber);
        tvNum.setTextColor(Color.parseColor("#2C5870"));
        tvNum.setTextSize(14);
        tvNum.setTypeface(null, Typeface.BOLD);
        tvNum.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(requireContext());
        boolean isFailed = "FAILED".equals(d.status);
        badge.setText(isFailed ? "Problème" : "En cours");
        badge.setTextColor(isFailed
                ? Color.parseColor("#B91C1C")
                : Color.parseColor("#2C5870"));
        badge.setTextSize(9);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(px(10), px(4), px(10), px(4));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(px(100));
        badgeBg.setColor(isFailed
                ? Color.parseColor("#FEE2E2")
                : Color.parseColor("#E0F2FE"));
        badge.setBackground(badgeBg);

        header.addView(tvNum);
        header.addView(badge);

        TextView tvClient = new TextView(requireContext());
        tvClient.setText(d.clientName);
        tvClient.setTextColor(Color.parseColor("#1B3A52"));
        tvClient.setTextSize(13);
        tvClient.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams clP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clP.setMargins(0, 0, 0, px(6));
        tvClient.setLayoutParams(clP);

        LinearLayout meta = new LinearLayout(requireContext());
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView tvDist = new TextView(requireContext());
        String dist = "";
        if (myLat != 0 && myLng != 0 && d.latitude != 0) {
            float[] results = new float[1];
            Location.distanceBetween(myLat, myLng,
                    d.latitude, d.longitude, results);
            dist = "📍 " + String.format(Locale.FRENCH,
                    "%.1f km", results[0] / 1000f);
        } else {
            dist = "📍 " + d.deliveryCity;
        }
        tvDist.setText(dist);
        tvDist.setTextColor(Color.parseColor("#4A7C94"));
        tvDist.setTextSize(11);
        tvDist.setTypeface(null, Typeface.BOLD);
        tvDist.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvPhone = new TextView(requireContext());
        tvPhone.setText("📞 Appeler");
        tvPhone.setTextColor(Color.parseColor("#2C5870"));
        tvPhone.setTextSize(11);
        tvPhone.setTypeface(null, Typeface.BOLD);
        tvPhone.setClickable(true);
        tvPhone.setFocusable(true);
        tvPhone.setOnClickListener(v -> startActivity(
                new Intent(Intent.ACTION_DIAL,
                        Uri.parse("tel:" + d.clientPhone))));

        meta.addView(tvDist);
        meta.addView(tvPhone);

        card.addView(header);
        card.addView(tvClient);
        card.addView(meta);

        card.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putInt("delivery_id", d.deliveryId);
            DriverDeliveryDetailFragment f =
                    new DriverDeliveryDetailFragment();
            f.setArguments(args);
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainerDriver, f)
                    .addToBackStack(null)
                    .commit();
        });

        return card;
    }

    private void getMyPosition(boolean openMaps) {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION}, 100);
            return;
        }

        Toast.makeText(requireContext(), "Recherche de votre position...", Toast.LENGTH_SHORT).show();

        fusedLocation.getLastLocation().addOnSuccessListener(location -> {
            if (location == null || !isAdded()) {
                forceLocationUpdate(openMaps);
                return;
            }

            myLat = location.getLatitude();
            myLng = location.getLongitude();
            renderFromDb();

            String posMsg = String.format(Locale.FRENCH, "📍 %.4f, %.4f", myLat, myLng);
            Toast.makeText(requireContext(), posMsg, Toast.LENGTH_SHORT).show();

            if (openMaps) {
                openGoogleMaps(myLat, myLng);
            }
        }).addOnFailureListener(e -> {
            Toast.makeText(requireContext(),
                    "Impossible d'obtenir la position. Activez le GPS.",
                    Toast.LENGTH_LONG).show();
        });
    }

    private void forceLocationUpdate(boolean openMaps) {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        fusedLocation.getCurrentLocation(android.location.LocationRequest.QUALITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (location != null && isAdded()) {
                        myLat = location.getLatitude();
                        myLng = location.getLongitude();
                        renderFromDb();

                        if (openMaps) {
                            openGoogleMaps(myLat, myLng);
                        }
                    } else {
                        Toast.makeText(requireContext(),
                                "Position non disponible. Activez le GPS et réessayez.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void openGoogleMaps(double latitude, double longitude) {
        try {
            String uri = "geo:" + latitude + "," + longitude + "?z=15";
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            mapIntent.setPackage("com.google.android.apps.maps");
            startActivity(mapIntent);
        } catch (Exception e) {
            try {
                String uri = "geo:" + latitude + "," + longitude + "?q=" + latitude + "," + longitude;
                Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                startActivity(mapIntent);
            } catch (Exception e2) {
                String uri = "https://maps.google.com/?q=" + latitude + "," + longitude;
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                startActivity(browserIntent);
            }
        }
    }

    private DeliveryEntity mapToEntity(Map<String, Object> s) {
        DeliveryEntity e = new DeliveryEntity();
        e.deliveryId = toInt(s.get("delivery_id"));
        e.orderNumber = (String) s.get("order_number");
        e.status = (String) s.get("status");
        e.clientName = (String) s.get("client_name");
        e.clientPhone = (String) s.get("client_phone");
        e.deliveryAddress = (String) s.get("delivery_address");
        e.deliveryCity = (String) s.get("delivery_city");
        e.amount = s.get("amount") != null
                ? ((Double) s.get("amount")) : 0.0;
        e.paymentMethod = (String) s.get("payment_method");
        e.nbArticles = toInt(s.get("nb_articles"));
        e.stopOrder = toInt(s.get("stop_order"));
        e.latitude = s.get("latitude") != null
                ? ((Double) s.get("latitude")) : 0.0;
        e.longitude = s.get("longitude") != null
                ? ((Double) s.get("longitude")) : 0.0;
        e.synced = 1;
        return e;
    }

    private int toInt(Object o) {
        if (o == null) return 0;
        if (o instanceof Double) return ((Double) o).intValue();
        if (o instanceof Integer) return (Integer) o;
        return 0;
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] p = name.trim().split(" ");
        if (p.length >= 2)
            return ("" + p[0].charAt(0) + p[1].charAt(0)).toUpperCase();
        return ("" + p[0].charAt(0)).toUpperCase();
    }

    private int px(int dp) {
        return Math.round(dp * requireContext().getResources()
                .getDisplayMetrics().density);
    }
}
