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
import com.linkdelivery.app.api.models.Delivery;
import com.linkdelivery.app.utils.SessionManager;
import java.text.SimpleDateFormat;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DeliveriesFragment extends Fragment {
    private SessionManager session;
    private LinearLayout llResults;
    private ProgressBar progress;
    private Spinner spinnerStatus;
    private LinearLayout llDelivererChips;
    private EditText etSearch;
    private MaterialButton btnToday, btnWeek, btnMonth, btnSearch;

    private String selectedDateStart = "";
    private String selectedDateEnd   = "";
    private String activePeriod      = "today";
    private int    selectedDelivererId = -1;

    private List<Map<String, Object>> deliverersList = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_deliveries, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        llResults        = view.findViewById(R.id.llResults);
        progress         = view.findViewById(R.id.progressDeliveries);
        spinnerStatus    = view.findViewById(R.id.spinnerStatus);
        llDelivererChips = view.findViewById(R.id.llDelivererChips);
        etSearch         = view.findViewById(R.id.etSearch);
        btnToday         = view.findViewById(R.id.btnToday);
        btnWeek          = view.findViewById(R.id.btnWeek);
        btnMonth         = view.findViewById(R.id.btnMonth);
        btnSearch        = view.findViewById(R.id.btnSearch);

        ((TextView) view.findViewById(R.id.tvAvatarDel))
                .setText(getInitials(session.getFullName()));

        String[] statuts = {"Tous statuts", "PENDING", "FAILED", "DELIVERED"};
        spinnerStatus.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, statuts));

        setPeriod("today");
        btnToday.setOnClickListener(v -> setPeriod("today"));
        btnWeek.setOnClickListener(v  -> setPeriod("week"));
        btnMonth.setOnClickListener(v -> setPeriod("month"));
        btnSearch.setOnClickListener(v -> search());

        loadDeliverers();
    }

    private void loadDeliverers() {
        ApiClient.getService()
                .getDeliverers("Bearer " + session.getToken())
                .enqueue(new Callback<List<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<List<Map<String, Object>>> call,
                                           Response<List<Map<String, Object>>> r) {
                        if (!isAdded()) return;
                        if (r.isSuccessful() && r.body() != null) {
                            deliverersList = r.body();
                            buildDelivererChips();
                        }
                        search();
                    }
                    @Override
                    public void onFailure(Call<List<Map<String, Object>>> call,
                                          Throwable t) {
                        if (!isAdded()) return;
                        search();
                    }
                });
    }

    private void buildDelivererChips() {
        if (!isAdded()) return;
        llDelivererChips.removeAllViews();

        TextView chipAll = makeChip("Tous", -1);
        setChipActive(chipAll, true);
        llDelivererChips.addView(chipAll);

        for (Map<String, Object> d : deliverersList) {
            int uid    = ((Double) d.get("user_id")).intValue();
            String nom = (String) d.get("full_name");
            TextView chip = makeChip(nom, uid);
            llDelivererChips.addView(chip);
        }
    }

    private TextView makeChip(String label, int uid) {
        TextView chip = new TextView(requireContext());
        chip.setText(label);
        chip.setTextSize(11);
        chip.setTypeface(null, Typeface.BOLD);
        chip.setPadding(px(14), px(8), px(14), px(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, px(8), 0);
        chip.setLayoutParams(lp);
        chip.setClickable(true);
        chip.setFocusable(true);
        setChipActive(chip, false);

        chip.setOnClickListener(v -> {
            selectedDelivererId = uid;
            for (int i = 0; i < llDelivererChips.getChildCount(); i++) {
                View c = llDelivererChips.getChildAt(i);
                if (c instanceof TextView) setChipActive((TextView) c, false);
            }
            setChipActive(chip, true);
            search();
        });
        return chip;
    }

    private void setChipActive(TextView chip, boolean active) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(100));
        if (active) {
            bg.setColor(Color.parseColor("#2C5870"));
            chip.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.parseColor("#F7FAFC"));
            bg.setStroke(px(1), Color.parseColor("#CBD8E0"));
            chip.setTextColor(Color.parseColor("#1B3A52"));
        }
        chip.setBackground(bg);
    }

    private void setPeriod(String period) {
        activePeriod = period;
        Calendar cal = Calendar.getInstance();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.FRENCH);

        switch (period) {
            case "today":
                selectedDateStart = sdf.format(cal.getTime());
                selectedDateEnd   = sdf.format(cal.getTime());
                break;
            case "week":
                cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
                selectedDateStart = sdf.format(cal.getTime());
                cal.add(Calendar.DAY_OF_WEEK, 6);
                selectedDateEnd   = sdf.format(cal.getTime());
                break;
            case "month":
                cal.set(Calendar.DAY_OF_MONTH, 1);
                selectedDateStart = sdf.format(cal.getTime());
                cal.set(Calendar.DAY_OF_MONTH,
                        cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                selectedDateEnd   = sdf.format(cal.getTime());
                break;
        }

        int activeColor   = Color.parseColor("#2C5870");
        int inactiveColor = Color.parseColor("#F0F4F8");

        btnToday.setBackgroundColor(
                "today".equals(period) ? activeColor : inactiveColor);
        btnToday.setTextColor(
                "today".equals(period) ? Color.WHITE
                        : Color.parseColor("#1B3A52"));
        btnWeek.setBackgroundColor(
                "week".equals(period) ? activeColor : inactiveColor);
        btnWeek.setTextColor(
                "week".equals(period) ? Color.WHITE
                        : Color.parseColor("#1B3A52"));
        btnMonth.setBackgroundColor(
                "month".equals(period) ? activeColor : inactiveColor);
        btnMonth.setTextColor(
                "month".equals(period) ? Color.WHITE
                        : Color.parseColor("#1B3A52"));
    }

    private void search() {
        if (!isAdded()) return;
        progress.setVisibility(View.VISIBLE);
        llResults.removeAllViews();

        Map<String, String> filters = new HashMap<>();
        if (!selectedDateStart.isEmpty())
            filters.put("date_start", selectedDateStart);
        if (!selectedDateEnd.isEmpty())
            filters.put("date_end", selectedDateEnd);

        if (selectedDelivererId != -1)
            filters.put("deliverer_id",
                    String.valueOf(selectedDelivererId));

        String status = spinnerStatus.getSelectedItem().toString();
        if (!"Tous statuts".equals(status))
            filters.put("status", status);

        String q = etSearch.getText().toString().trim();
        if (!q.isEmpty()) filters.put("search", q);

        ApiClient.getService()
                .searchDeliveries("Bearer " + session.getToken(), filters)
                .enqueue(new Callback<List<Delivery>>() {
                    @Override
                    public void onResponse(Call<List<Delivery>> call,
                                           Response<List<Delivery>> response) {
                        if (!isAdded()) return;
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null)
                            return;
                        List<Delivery> list = response.body();
                        if (list.isEmpty()) {
                            TextView empty = new TextView(requireContext());
                            empty.setText("Aucune livraison trouvée");
                            empty.setTextColor(Color.parseColor("#4A7C94"));
                            empty.setGravity(android.view.Gravity.CENTER);
                            empty.setPadding(0, px(32), 0, 0);
                            llResults.addView(empty);
                        } else {
                            for (Delivery d : list)
                                llResults.addView(buildDeliveryCard(d));
                            TextView pag = new TextView(requireContext());
                            pag.setText(list.size() + " livraison(s)");
                            pag.setTextColor(Color.parseColor("#4A7C94"));
                            pag.setTextSize(11);
                            pag.setGravity(android.view.Gravity.CENTER);
                            pag.setPadding(0, px(8), 0, px(16));
                            llResults.addView(pag);
                        }
                    }
                    @Override
                    public void onFailure(Call<List<Delivery>> call,
                                          Throwable t) {
                        if (!isAdded()) return;
                        progress.setVisibility(View.GONE);
                        Toast.makeText(requireContext(),
                                "Erreur réseau", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private View buildDeliveryCard(Delivery d) {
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

        header.addView(tvNum);
        header.addView(makeBadge(d.status));

        String clientName = d.clientName != null ? d.clientName
                : (d.client != null ? d.client.name : "");
        TextView tvClient = new TextView(requireContext());
        tvClient.setText(clientName);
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

        String livreurName = d.delivererName != null ? d.delivererName
                : (d.deliverer != null ? d.deliverer.name : "");
        TextView tvLivreur = new TextView(requireContext());
        tvLivreur.setText(livreurName);
        tvLivreur.setTextColor(Color.parseColor("#4A7C94"));
        tvLivreur.setTextSize(11);
        tvLivreur.setTypeface(null, Typeface.BOLD);
        tvLivreur.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvAmount = new TextView(requireContext());
        tvAmount.setText(String.format(Locale.FRENCH, "%.3f DT", d.amount));
        tvAmount.setTextColor(Color.parseColor("#2C5870"));
        tvAmount.setTextSize(11);
        tvAmount.setTypeface(null, Typeface.BOLD);

        meta.addView(tvLivreur);
        meta.addView(tvAmount);

        card.addView(header);
        card.addView(tvClient);
        card.addView(meta);
        card.setOnClickListener(v -> openDetail(d.deliveryId));
        return card;
    }

    private TextView makeBadge(String status) {
        TextView badge = new TextView(requireContext());
        boolean isFailed    = "FAILED".equals(status);
        boolean isDelivered = "DELIVERED".equals(status);
        if (isFailed) {
            badge.setText("Problème");
            badge.setTextColor(Color.parseColor("#B91C1C"));
            badge.setBackground(roundedBg("#FEE2E2", "#FECACA"));
        } else if (isDelivered) {
            badge.setText("Livrée");
            badge.setTextColor(Color.parseColor("#047857"));
            badge.setBackground(roundedBg("#D1FAE5", "#A7F3D0"));
        } else {
            badge.setText("En cours");
            badge.setTextColor(Color.parseColor("#2C5870"));
            badge.setBackground(roundedBg("#E0F2FE", "#BAE6FD"));
        }
        badge.setTextSize(9);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(px(10), px(4), px(10), px(4));
        return badge;
    }

    private GradientDrawable roundedBg(String fill, String stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(px(100));
        d.setColor(Color.parseColor(fill));
        d.setStroke(px(1), Color.parseColor(stroke));
        return d;
    }

    private void openDetail(int deliveryId) {
        Bundle args = new Bundle();
        args.putInt("delivery_id", deliveryId);
        DeliveryDetailFragment f = new DeliveryDetailFragment();
        f.setArguments(args);
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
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
