package com.linkdelivery.app.ui.controller;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.api.models.Delivery;
import com.linkdelivery.app.api.models.OrderItem;
import com.linkdelivery.app.utils.SessionManager;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DeliveryDetailFragment extends Fragment {
    private SessionManager session;
    private int deliveryId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_delivery_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        if (getArguments() != null) {
            deliveryId = getArguments().getInt("delivery_id", -1);
        }

        TextView tvAvatar = view.findViewById(R.id.tvAvatarDetail);
        tvAvatar.setText(getInitials(session.getFullName()));

        view.findViewById(R.id.btnBack).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager().popBackStack());

        if (deliveryId != -1) loadDetail(view);
    }

    private void loadDetail(View view) {
        ApiClient.getService()
                .getDeliveryDetail("Bearer " + session.getToken(), deliveryId)
                .enqueue(new Callback<Delivery>() {
                    @Override
                    public void onResponse(Call<Delivery> call,
                                           Response<Delivery> response) {
                        if (!isAdded()) return;
                        if (!response.isSuccessful() || response.body() == null) return;
                        Delivery d = response.body();
                        bindUI(view, d);
                    }

                    @Override
                    public void onFailure(Call<Delivery> call, Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(),
                                "Erreur réseau", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void bindUI(View view, Delivery d) {
        TextView tvOrder = view.findViewById(R.id.tvOrderNumber);
        tvOrder.setText(d.orderNumber);

        TextView tvBadge = view.findViewById(R.id.tvStatusBadge);
        boolean isFailed    = "FAILED".equals(d.status);
        boolean isDelivered = "DELIVERED".equals(d.status);
        if (isFailed) {
            tvBadge.setText("Problème");
            tvBadge.setTextColor(Color.parseColor("#B91C1C"));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(px(100)); bg.setColor(Color.parseColor("#FEE2E2"));
            tvBadge.setBackground(bg);
        } else if (isDelivered) {
            tvBadge.setText("Livrée");
            tvBadge.setTextColor(Color.parseColor("#047857"));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(px(100)); bg.setColor(Color.parseColor("#D1FAE5"));
            tvBadge.setBackground(bg);
        } else {
            tvBadge.setText("En cours");
            tvBadge.setTextColor(Color.parseColor("#2C5870"));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(px(100)); bg.setColor(Color.parseColor("#E0F2FE"));
            tvBadge.setBackground(bg);
        }
        tvBadge.setPadding(px(10), px(4), px(10), px(4));

        TextView tvDate = view.findViewById(R.id.tvScheduledDate);
        tvDate.setText(d.scheduledDate != null
                ? d.scheduledDate.toString().substring(0, 10) : "");

        String clientName  = d.client != null ? d.client.name  : "";
        String clientPhone = d.client != null ? d.client.phone : "";
        ((TextView) view.findViewById(R.id.tvClientName)).setText(clientName);
        ((TextView) view.findViewById(R.id.tvClientAddress))
                .setText("📍 " + d.deliveryAddress + ", " + d.deliveryCity);
        ((TextView) view.findViewById(R.id.tvClientPhone))
                .setText("📞 " + clientPhone);

        view.findViewById(R.id.btnCallClient).setOnClickListener(v -> {
            startActivity(new Intent(Intent.ACTION_DIAL,
                    Uri.parse("tel:" + clientPhone)));
        });

        view.findViewById(R.id.btnNavigate).setOnClickListener(v -> {
            String uri = "geo:" + d.latitude + "," + d.longitude
                    + "?q=" + d.latitude + "," + d.longitude
                    + "(" + clientName + ")";
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            mapIntent.setPackage("com.google.android.apps.maps");
            if (mapIntent.resolveActivity(
                    requireActivity().getPackageManager()) != null) {
                startActivity(mapIntent);
            } else {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://maps.google.com/?q="
                                + d.latitude + "," + d.longitude)));
            }
        });

        LinearLayout llItems = view.findViewById(R.id.llItems);
        llItems.removeAllViews();
        if (d.items != null) {
            for (OrderItem item : d.items) {
                llItems.addView(buildItemRow(item));
            }
        }

        ((TextView) view.findViewById(R.id.tvTotal))
                .setText(String.format(Locale.FRENCH, "%.3f DT", d.amount));

        String livreurName = d.deliverer != null ? d.deliverer.name : "";
        ((TextView) view.findViewById(R.id.tvDelivererInfo))
                .setText("🚚 Livreur : " + livreurName);
        ((TextView) view.findViewById(R.id.tvPaymentMethod))
                .setText("💳 Paiement : " + formatPayment(d.paymentMethod));

        CardView cardFailure = view.findViewById(R.id.cardFailure);
        if (isFailed && d.failureReason != null && !d.failureReason.isEmpty()) {
            cardFailure.setVisibility(View.VISIBLE);
            ((TextView) view.findViewById(R.id.tvFailureReason))
                    .setText(d.failureReason);
        } else {
            cardFailure.setVisibility(View.GONE);
        }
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

        View div = new View(requireContext());
        div.setBackgroundColor(Color.parseColor("#CBD8E0"));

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
        tvRef.setText("Réf: " + item.reference
                + "  ×" + item.quantity);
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

    private String formatPayment(String method) {
        if (method == null) return "---";
        switch (method) {
            case "CASH":    return "Espèces";
            case "CARD":    return "Carte bancaire";
            case "PREPAID": return "Prépayé";
            default:        return method;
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
