package com.linkdelivery.app.ui.controller;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.utils.SessionManager;
import java.text.SimpleDateFormat;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DashboardFragment extends Fragment {
    private SessionManager session;
    private TextView tvHeaderName, tvAvatar, tvDate;
    private TextView tvStatPending, tvStatDeliverers, tvStatFailed;
    private LinearLayout llDeliverers;
    private ProgressBar progressDashboard;

    private final int[] avatarColors = {
            Color.parseColor("#2563EB"),
            Color.parseColor("#10B981"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#8B5CF6"),
            Color.parseColor("#EF4444")
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session           = new SessionManager(requireContext());
        tvHeaderName      = view.findViewById(R.id.tvHeaderName);
        tvAvatar          = view.findViewById(R.id.tvAvatar);
        tvDate            = view.findViewById(R.id.tvDate);
        tvStatPending     = view.findViewById(R.id.tvStatPending);
        tvStatDeliverers  = view.findViewById(R.id.tvStatDeliverers);
        tvStatFailed      = view.findViewById(R.id.tvStatFailed);
        llDeliverers      = view.findViewById(R.id.llDeliverers);
        progressDashboard = view.findViewById(R.id.progressDashboard);

        String fullName = session.getFullName();
        tvHeaderName.setText(fullName);
        tvAvatar.setText(getInitials(fullName));

        String date = new SimpleDateFormat(
                "dd MMMM yyyy", Locale.FRENCH).format(new Date());
        tvDate.setText("📅 Journée du " + date);

        loadDashboard();
    }

    private void loadDashboard() {
        progressDashboard.setVisibility(View.VISIBLE);
        llDeliverers.setVisibility(View.GONE);

        ApiClient.getService()
                .getDashboardByDeliverer("Bearer " + session.getToken())
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!isAdded()) return;
                        progressDashboard.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) return;

                        Map<String, Object> body = response.body();
                        Map<String, Object> summary =
                                (Map<String, Object>) body.get("summary");
                        if (summary != null) {
                            tvStatPending.setText(
                                    String.valueOf(toInt(summary.get("pending"))));
                            tvStatFailed.setText(
                                    String.valueOf(toInt(summary.get("failed"))));
                        }

                        List<Map<String, Object>> deliverers =
                                (List<Map<String, Object>>) body.get("deliverers");
                        if (deliverers == null) return;

                        tvStatDeliverers.setText(
                                String.valueOf(deliverers.size()));
                        llDeliverers.setVisibility(View.VISIBLE);
                        llDeliverers.removeAllViews();

                        for (int i = 0; i < deliverers.size(); i++) {
                            llDeliverers.addView(
                                    buildDelivererRow(deliverers.get(i), i));
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call,
                                          Throwable t) {
                        if (!isAdded()) return;
                        progressDashboard.setVisibility(View.GONE);
                        Toast.makeText(requireContext(),
                                "Erreur réseau", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private View buildDelivererRow(Map<String, Object> d, int idx) {
        String name    = (String) d.get("deliverer_name");
        int total      = toInt(d.get("total"));
        int pending    = toInt(d.get("pending"));
        int failed     = toInt(d.get("failed"));
        int delivered  = toInt(d.get("delivered"));
        int color      = avatarColors[idx % avatarColors.length];
        int delivererId= toInt(d.get("deliverer_id"));
        List<Map<String, Object>> deliveries =
                (List<Map<String, Object>>) d.get("deliveries");

        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rootP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rootP.setMargins(0, 0, 0, px(12));
        root.setLayoutParams(rootP);
        root.setBackgroundResource(R.drawable.deliverer_row_bg);
        root.setClipToOutline(true);

        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(px(14), px(12), px(14), px(8));
        header.setClickable(true);
        header.setFocusable(true);
        header.setBackground(ripple());

        TextView av = new TextView(requireContext());
        av.setText(getInitials(name));
        av.setTextColor(Color.WHITE);
        av.setTextSize(12);
        av.setTypeface(null, Typeface.BOLD);
        av.setGravity(android.view.Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(color);
        av.setBackground(circle);
        LinearLayout.LayoutParams avP =
                new LinearLayout.LayoutParams(px(36), px(36));
        avP.setMarginEnd(px(10));
        av.setLayoutParams(avP);

        LinearLayout info = new LinearLayout(requireContext());
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvName = new TextView(requireContext());
        tvName.setText(name);
        tvName.setTextColor(Color.parseColor("#1B3A52"));
        tvName.setTextSize(13);
        tvName.setTypeface(null, Typeface.BOLD);

        TextView tvSub = new TextView(requireContext());
        String sub = "";
        if (failed > 0)  sub += "⚠️ " + failed + " problème(s)  ";
        if (pending > 0) sub += "🔄 " + pending + " en cours";
        if (sub.isEmpty()) sub = "✅ Tout livré";
        tvSub.setText(sub);
        tvSub.setTextColor(Color.parseColor("#4A7C94"));
        tvSub.setTextSize(10);

        info.addView(tvName);
        info.addView(tvSub);

        int activeCount = pending + failed;
        TextView tvTotal = new TextView(requireContext());
        tvTotal.setText(String.valueOf(activeCount));
        tvTotal.setTextColor(Color.parseColor("#2C5870"));
        tvTotal.setTextSize(22);
        tvTotal.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams totalP =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        totalP.setMarginEnd(px(6));
        tvTotal.setLayoutParams(totalP);

        TextView chevron = new TextView(requireContext());
        chevron.setText("▾");
        chevron.setTextColor(Color.parseColor("#4A7C94"));
        chevron.setTextSize(14);

        header.addView(av);
        header.addView(info);
        header.addView(tvTotal);
        header.addView(chevron);

        LinearLayout bar = new LinearLayout(requireContext());
        bar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams barP =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, px(5));
        barP.setMargins(px(14), 0, px(14), px(8));
        bar.setLayoutParams(barP);
        bar.setBackgroundResource(R.drawable.progress_bg);
        bar.setClipToOutline(true);

        int activeTotal = pending + failed;
        if (activeTotal > 0) {
            addBarSegment(bar, pending, activeTotal, "#F59E0B");
            addBarSegment(bar, failed,  activeTotal, "#DC2626");
        }

        LinearLayout dropdown = new LinearLayout(requireContext());
        dropdown.setOrientation(LinearLayout.VERTICAL);
        dropdown.setVisibility(View.GONE);
        dropdown.setBackgroundColor(Color.parseColor("#F7FAFC"));

        dropdown.addView(divider());

        if (deliveries != null && !deliveries.isEmpty()) {
            for (Map<String, Object> del : deliveries) {
                dropdown.addView(buildDeliveryItem(del));
            }
        } else {
            TextView empty = new TextView(requireContext());
            empty.setText("Aucune livraison en attente");
            empty.setTextColor(Color.parseColor("#4A7C94"));
            empty.setTextSize(12);
            empty.setPadding(px(16), px(12), px(16), px(12));
            dropdown.addView(empty);
        }

        dropdown.addView(divider());

        LinearLayout actions = new LinearLayout(requireContext());
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(px(14), px(8), px(14), px(10));

        MaterialButton btnMsg = new MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
        );
        btnMsg.setText("📨 Message");
        btnMsg.setTextColor(Color.parseColor("#2C5870"));
        btnMsg.setTextSize(11);
        btnMsg.setTypeface(null, Typeface.BOLD);
        btnMsg.setBackgroundColor(Color.parseColor("#EFF6FF"));
        LinearLayout.LayoutParams btnP =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        btnMsg.setLayoutParams(btnP);

        final int fDelivererId = delivererId;
        final String fName     = name;
        final int fColor       = color;
        btnMsg.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putInt("user_id",    fDelivererId);
            args.putString("user_name", fName);
            args.putInt("user_color",  fColor);
            ConversationFragment conv = new ConversationFragment();
            conv.setArguments(args);
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, conv)
                    .addToBackStack(null)
                    .commit();
            ((ControllerMainActivity) requireActivity())
                    .binding.bottomNav
                    .setSelectedItemId(R.id.nav_messages);
        });

        actions.addView(btnMsg);
        dropdown.addView(actions);

        header.setOnClickListener(v -> {
            boolean isOpen = dropdown.getVisibility() == View.VISIBLE;
            dropdown.setVisibility(isOpen ? View.GONE : View.VISIBLE);
            chevron.setText(isOpen ? "▾" : "▴");
        });

        root.addView(header);
        root.addView(bar);
        root.addView(dropdown);
        return root;
    }

    private View buildDeliveryItem(Map<String, Object> del) {
        String orderNum    = (String) del.get("order_number");
        String status      = (String) del.get("status");
        String clientName  = (String) del.get("client_name");
        String clientPhone = (String) del.get("client_phone");
        String city        = (String) del.get("delivery_city");
        double amount      = del.get("amount") != null
                ? (Double) del.get("amount") : 0.0;
        int deliveryId     = toInt(del.get("delivery_id"));

        LinearLayout item = new LinearLayout(requireContext());
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(px(18), px(10), px(14), px(10));
        item.setClickable(true);
        item.setFocusable(true);
        item.setBackground(ripple());

        LinearLayout top = new LinearLayout(requireContext());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams topP =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        topP.setMargins(0, 0, 0, px(3));
        top.setLayoutParams(topP);

        TextView tvNum = new TextView(requireContext());
        tvNum.setText(orderNum);
        tvNum.setTextColor(Color.parseColor("#2C5870"));
        tvNum.setTextSize(12);
        tvNum.setTypeface(null, Typeface.BOLD);
        tvNum.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        boolean isFailed = "FAILED".equals(status);
        TextView badge   = new TextView(requireContext());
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

        top.addView(tvNum);
        top.addView(badge);

        TextView tvClient = new TextView(requireContext());
        tvClient.setText(clientName);
        tvClient.setTextColor(Color.parseColor("#1B3A52"));
        tvClient.setTextSize(12);
        tvClient.setTypeface(null, Typeface.BOLD);

        LinearLayout meta = new LinearLayout(requireContext());
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams metaP =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        metaP.topMargin = px(4);
        meta.setLayoutParams(metaP);

        TextView tvCity = new TextView(requireContext());
        tvCity.setText("📍 " + city);
        tvCity.setTextColor(Color.parseColor("#4A7C94"));
        tvCity.setTextSize(10);
        tvCity.setTypeface(null, Typeface.BOLD);
        tvCity.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvAmount = new TextView(requireContext());
        tvAmount.setText(String.format(Locale.FRENCH, "%.3f DT", amount));
        tvAmount.setTextColor(Color.parseColor("#2C5870"));
        tvAmount.setTextSize(10);
        tvAmount.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams amtP =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        amtP.setMarginEnd(px(10));
        tvAmount.setLayoutParams(amtP);

        TextView tvPhone = new TextView(requireContext());
        tvPhone.setText("📞");
        tvPhone.setTextSize(14);
        tvPhone.setClickable(true);
        tvPhone.setFocusable(true);
        tvPhone.setOnClickListener(v -> startActivity(
                new android.content.Intent(android.content.Intent.ACTION_DIAL,
                        android.net.Uri.parse("tel:" + clientPhone))));

        meta.addView(tvCity);
        meta.addView(tvAmount);
        meta.addView(tvPhone);

        item.addView(top);
        item.addView(tvClient);
        item.addView(meta);
        item.addView(divider());

        item.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putInt("delivery_id", deliveryId);
            DeliveryDetailFragment f = new DeliveryDetailFragment();
            f.setArguments(args);
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, f)
                    .addToBackStack(null)
                    .commit();
        });

        return item;
    }

    private void addBarSegment(LinearLayout bar, int count,
                               int total, String hex) {
        if (count <= 0) return;
        View seg = new View(requireContext());
        seg.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT,
                (float) count / total));
        seg.setBackgroundColor(Color.parseColor(hex));
        bar.addView(seg);
    }

    private View divider() {
        View v = new View(requireContext());
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(1)));
        v.setBackgroundColor(Color.parseColor("#CBD8E0"));
        return v;
    }

    private android.graphics.drawable.RippleDrawable ripple() {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#1A2C5870")), null, null);
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] p = name.trim().split(" ");
        if (p.length >= 2)
            return ("" + p[0].charAt(0) + p[1].charAt(0)).toUpperCase();
        return ("" + p[0].charAt(0)).toUpperCase();
    }

    private int toInt(Object o) {
        if (o == null) return 0;
        if (o instanceof Double)  return ((Double) o).intValue();
        if (o instanceof Integer) return (Integer) o;
        return 0;
    }

    private int px(int dp) {
        return Math.round(dp * requireContext().getResources()
                .getDisplayMetrics().density);
    }
}
