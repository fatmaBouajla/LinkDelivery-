package com.linkdelivery.app.ui.driver;

import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.api.models.Delivery;
import com.linkdelivery.app.api.models.OrderItem;
import com.linkdelivery.app.db.AppDatabase;
import com.linkdelivery.app.db.entities.DeliveryEntity;
import com.linkdelivery.app.utils.SessionManager;
import java.text.SimpleDateFormat;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DriverDeliveryDetailFragment extends Fragment {
    private SessionManager session;
    private AppDatabase db;
    private int deliveryId;
    private DeliveryEntity localDelivery;
    private String selectedStatus = "PENDING";
    private String selectedReason = "";
    private ProgressDialog progressDialog;

    private TextView statusDelivered, statusFailed;
    private TextView tvReasonsLabel;
    private LinearLayout llReasons;
    private EditText etFailureReason;

    private final String[] reasons = {
            "Client absent",
            "Adresse erronée",
            "Annulation client",
            "Problème de stock",
            "Accès impossible"
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_driver_delivery_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        session = new SessionManager(requireContext());
        db = AppDatabase.getInstance(requireContext());

        if (getArguments() != null) {
            deliveryId = getArguments().getInt("delivery_id", -1);
        }

        ((TextView) view.findViewById(R.id.tvAvatarDriverDetail))
                .setText(getInitials(session.getFullName()));

        statusDelivered = view.findViewById(R.id.statusDelivered);
        statusFailed = view.findViewById(R.id.statusFailed);
        tvReasonsLabel = view.findViewById(R.id.tvReasonsLabel);
        llReasons = view.findViewById(R.id.llReasons);
        etFailureReason = view.findViewById(R.id.etFailureReason);

        localDelivery = db.deliveryDao().getById(deliveryId);
        if (localDelivery != null) {
            bindLocalData(view, localDelivery);
        }

        loadArticles(view);
        setupStatusButtons(view);
        buildReasonButtons();

        view.findViewById(R.id.btnSaveStatus).setOnClickListener(v -> saveStatus());
        view.findViewById(R.id.btnUrgence).setOnClickListener(v -> openUrgence());
        view.findViewById(R.id.btnBackDriver).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager().popBackStack());
    }

    private void bindLocalData(View view, DeliveryEntity d) {
        ((TextView) view.findViewById(R.id.tvDriverClientName))
                .setText(d.clientName);
        ((TextView) view.findViewById(R.id.tvDriverClientPhone))
                .setText("📞 " + d.clientPhone);
        ((TextView) view.findViewById(R.id.tvDriverClientAddress))
                .setText("📍 " + d.deliveryAddress + ", " + d.deliveryCity);
        ((TextView) view.findViewById(R.id.tvDriverOrderNum))
                .setText("📦 Commande " + d.orderNumber);
        ((TextView) view.findViewById(R.id.tvDriverTotal))
                .setText(String.format(Locale.FRENCH, "%.3f DT", d.amount));
        ((TextView) view.findViewById(R.id.tvDriverPayment))
                .setText("💳 Paiement : " + formatPayment(d.paymentMethod));

        view.findViewById(R.id.btnDriverCallClient).setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_DIAL,
                        Uri.parse("tel:" + d.clientPhone))));

        view.findViewById(R.id.btnDriverNavigate).setOnClickListener(v -> {
            String uri = "geo:" + d.latitude + "," + d.longitude
                    + "?q=" + d.latitude + "," + d.longitude
                    + "(" + d.clientName + ")";
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            mapIntent.setPackage("com.google.android.apps.maps");
            if (mapIntent.resolveActivity(requireActivity().getPackageManager()) != null) {
                startActivity(mapIntent);
            } else {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://maps.google.com/?q="
                                + d.latitude + "," + d.longitude)));
            }
        });

        selectedStatus = d.status;
        updateStatusUI();
    }

    private void loadArticles(View view) {
        ApiClient.getService()
                .getDeliveryDetail("Bearer " + session.getToken(), deliveryId)
                .enqueue(new Callback<Delivery>() {
                    @Override
                    public void onResponse(Call<Delivery> call,
                                           Response<Delivery> response) {
                        if (!isAdded()) return;
                        if (!response.isSuccessful() || response.body() == null) return;
                        Delivery d = response.body();
                        LinearLayout llItems = view.findViewById(R.id.llDriverItems);
                        llItems.removeAllViews();
                        if (d.items != null) {
                            for (OrderItem item : d.items) {
                                llItems.addView(buildItemRow(item));
                            }
                        }
                    }

                    @Override
                    public void onFailure(Call<Delivery> call, Throwable t) {
                    }
                });
    }

    private void setupStatusButtons(View view) {
        selectedStatus = localDelivery != null ? localDelivery.status : "PENDING";
        if ("PENDING".equals(selectedStatus))
            selectedStatus = "DELIVERED";

        updateStatusUI();

        statusDelivered.setOnClickListener(v -> {
            selectedStatus = "DELIVERED";
            updateStatusUI();
        });
        statusFailed.setOnClickListener(v -> {
            selectedStatus = "FAILED";
            updateStatusUI();
        });
    }

    private void updateStatusUI() {
        setStatusStyle(statusDelivered, "DELIVERED".equals(selectedStatus), "#10B981");
        setStatusStyle(statusFailed, "FAILED".equals(selectedStatus), "#DC2626");

        boolean showReasons = "FAILED".equals(selectedStatus);
        tvReasonsLabel.setVisibility(showReasons ? View.VISIBLE : View.GONE);
        llReasons.setVisibility(showReasons ? View.VISIBLE : View.GONE);
        etFailureReason.setVisibility(showReasons ? View.VISIBLE : View.GONE);
    }

    private void setStatusStyle(TextView tv, boolean active, String color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(100));
        if (active) {
            bg.setColor(Color.parseColor(color));
            tv.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.parseColor("#F7FAFC"));
            bg.setStroke(px(1), Color.parseColor("#CBD8E0"));
            tv.setTextColor(Color.parseColor("#1B3A52"));
        }
        tv.setBackground(bg);
    }

    private void buildReasonButtons() {
        llReasons.removeAllViews();
        for (String reason : reasons) {
            TextView btn = new TextView(requireContext());
            btn.setText(reason);
            btn.setTextSize(11);
            btn.setTypeface(null, Typeface.BOLD);
            btn.setTextColor(Color.parseColor("#1B3A52"));
            btn.setPadding(px(12), px(8), px(12), px(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, px(8), px(8));
            btn.setLayoutParams(lp);
            btn.setClickable(true);
            btn.setFocusable(true);

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(px(100));
            bg.setColor(Color.parseColor("#F7FAFC"));
            bg.setStroke(px(1), Color.parseColor("#CBD8E0"));
            btn.setBackground(bg);

            btn.setOnClickListener(v -> {
                selectedReason = reason;
                etFailureReason.setText(reason + " - ");
                for (int i = 0; i < llReasons.getChildCount(); i++) {
                    View child = llReasons.getChildAt(i);
                    if (child instanceof TextView) {
                        GradientDrawable d = new GradientDrawable();
                        d.setCornerRadius(px(100));
                        d.setColor(Color.parseColor("#F7FAFC"));
                        d.setStroke(px(1), Color.parseColor("#CBD8E0"));
                        child.setBackground(d);
                        ((TextView) child).setTextColor(Color.parseColor("#1B3A52"));
                    }
                }
                GradientDrawable active = new GradientDrawable();
                active.setCornerRadius(px(100));
                active.setColor(Color.parseColor("#DC2626"));
                btn.setBackground(active);
                btn.setTextColor(Color.WHITE);
            });

            llReasons.addView(btn);
        }
    }

    private void saveStatus() {
        if ("FAILED".equals(selectedStatus)) {
            String reason = etFailureReason.getText().toString().trim();
            if (reason.isEmpty()) {
                Toast.makeText(requireContext(),
                        "Veuillez préciser la raison", Toast.LENGTH_SHORT).show();
                return;
            }
            selectedReason = reason;
        }

        if ("DELIVERED".equals(selectedStatus)) {
            db.deliveryDao().updateStatus(deliveryId, selectedStatus, selectedReason);
            Toast.makeText(requireContext(),
                    "✅ Livraison marquée — sync ce soir à 23h59",
                    Toast.LENGTH_LONG).show();
            requireActivity().getSupportFragmentManager().popBackStack();

        } else if ("FAILED".equals(selectedStatus)) {
            syncFailedToServerAndClose();
        }
    }

    private void syncFailedToServerAndClose() {
        progressDialog = new ProgressDialog(requireContext());
        progressDialog.setMessage("Envoi en cours...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        Map<String, String> body = new HashMap<>();
        body.put("status", "FAILED");
        body.put("failure_reason", selectedReason);

        ApiClient.getService()
                .updateDeliveryStatus("Bearer " + session.getToken(), deliveryId, body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }

                        if (!isAdded()) return;

                        if (response.isSuccessful()) {
                            db.deliveryDao().updateStatus(deliveryId, "FAILED", selectedReason);
                            db.deliveryDao().markSynced(deliveryId);

                            Toast.makeText(requireContext(),
                                    "⚠️ Problème signalé au contrôleur",
                                    Toast.LENGTH_LONG).show();

                            requireActivity().getSupportFragmentManager().popBackStack();

                        } else {
                            String errorMsg = "Erreur serveur";
                            try {
                                if (response.errorBody() != null) {
                                    errorMsg = response.errorBody().string();
                                }
                            } catch (Exception e) {}

                            Log.e("FAILED_SYNC", "Erreur HTTP: " + response.code() + " - " + errorMsg);
                            Toast.makeText(requireContext(),
                                    "Erreur: " + errorMsg,
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }

                        Log.e("FAILED_SYNC", "Échec réseau", t);
                        Toast.makeText(requireContext(),
                                "Erreur de connexion: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void openUrgence() {
        Bundle args = new Bundle();
        args.putInt("delivery_id", deliveryId);
        args.putString("order_number",
                localDelivery != null ? localDelivery.orderNumber : "");
        UrgenceFragment f = new UrgenceFragment();
        f.setArguments(args);
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainerDriver, f)
                .addToBackStack(null)
                .commit();
    }

    private View buildItemRow(OrderItem item) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, px(8));
        row.setLayoutParams(lp);
        row.setPadding(0, px(8), 0, px(8));

        LinearLayout info = new LinearLayout(requireContext());
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText(item.label);
        tvLabel.setTextColor(Color.parseColor("#1B3A52"));
        tvLabel.setTextSize(13);
        tvLabel.setTypeface(null, Typeface.BOLD);

        TextView tvRef = new TextView(requireContext());
        tvRef.setText("Réf: " + item.reference + "  ×" + item.quantity);
        tvRef.setTextColor(Color.parseColor("#4A7C94"));
        tvRef.setTextSize(10);

        info.addView(tvLabel);
        info.addView(tvRef);

        TextView tvPrice = new TextView(requireContext());
        tvPrice.setText(String.format(Locale.FRENCH,
                "%.3f DT", item.unitPrice * item.quantity));
        tvPrice.setTextColor(Color.parseColor("#2C5870"));
        tvPrice.setTextSize(13);
        tvPrice.setTypeface(null, Typeface.BOLD);

        row.addView(info);
        row.addView(tvPrice);
        return row;
    }

    private String formatPayment(String m) {
        if (m == null) return "---";
        switch (m) {
            case "CASH":    return "Espèces";
            case "CARD":    return "Carte bancaire";
            case "PREPAID": return "Prépayé";
            default:        return m;
        }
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
