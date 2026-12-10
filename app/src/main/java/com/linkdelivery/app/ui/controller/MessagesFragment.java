package com.linkdelivery.app.ui.controller;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.utils.SessionManager;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MessagesFragment extends Fragment {
    private SessionManager session;
    private LinearLayout llConversations, llAlerts;
    private EditText etSearch;
    private List<Map<String, Object>> allConversations = new ArrayList<>();
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pollRunnable;
    private static final int POLL_INTERVAL = 5000;

    private final int[] avatarColors = {
            Color.parseColor("#2563EB"),
            Color.parseColor("#10B981"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#8B5CF6")
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_messages, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        llConversations = view.findViewById(R.id.llConversations);
        llAlerts        = view.findViewById(R.id.llAlerts);
        etSearch        = view.findViewById(R.id.etSearchMsg);

        ((TextView) view.findViewById(R.id.tvAvatarMsg))
                .setText(getInitials(session.getFullName()));

        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                filterConversations(s.toString());
            }
            public void afterTextChanged(android.text.Editable s) {}
        });

        loadConversations();
        loadAlerts();
        startPolling();
    }

    private void startPolling() {
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isAdded()) return;
                loadConversations();
                loadAlerts();
                handler.postDelayed(this, POLL_INTERVAL);
            }
        };
        handler.postDelayed(pollRunnable, POLL_INTERVAL);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handler.removeCallbacks(pollRunnable);
    }

    private void loadConversations() {
        ApiClient.getService()
                .getConversations("Bearer " + session.getToken())
                .enqueue(new Callback<List<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<List<Map<String, Object>>> call,
                                           Response<List<Map<String, Object>>> response) {
                        if (!isAdded()) return;
                        if (!response.isSuccessful() || response.body() == null) return;
                        allConversations = response.body();
                        renderConversations(allConversations);
                    }
                    @Override
                    public void onFailure(Call<List<Map<String, Object>>> call,
                                          Throwable t) {}
                });
    }

    private void loadAlerts() {
        ApiClient.getService()
                .getAlerts("Bearer " + session.getToken())
                .enqueue(new Callback<List<com.linkdelivery.app.api.models.Alert>>() {
                    @Override
                    public void onResponse(
                            Call<List<com.linkdelivery.app.api.models.Alert>> call,
                            Response<List<com.linkdelivery.app.api.models.Alert>> response) {
                        if (!isAdded()) return;
                        if (!response.isSuccessful() || response.body() == null) return;
                        llAlerts.removeAllViews();
                        for (com.linkdelivery.app.api.models.Alert a : response.body()) {
                            llAlerts.addView(buildAlertCard(a));
                        }
                    }
                    @Override
                    public void onFailure(
                            Call<List<com.linkdelivery.app.api.models.Alert>> call,
                            Throwable t) {}
                });
    }

    private void filterConversations(String query) {
        if (query.isEmpty()) {
            renderConversations(allConversations);
            return;
        }
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> c : allConversations) {
            String name = (String) c.get("full_name");
            if (name != null && name.toLowerCase().contains(query.toLowerCase())) {
                filtered.add(c);
            }
        }
        renderConversations(filtered);
    }

    private void renderConversations(List<Map<String, Object>> list) {
        if (!isAdded()) return;
        llConversations.removeAllViews();
        for (int i = 0; i < list.size(); i++) {
            llConversations.addView(buildConvItem(list.get(i), i));
            if (i < list.size() - 1) llConversations.addView(divider());
        }
    }

    private View buildConvItem(Map<String, Object> conv, int idx) {
        String fullName    = (String) conv.get("full_name");
        String lastMessage = (String) conv.get("last_message");
        int unread = conv.get("unread_count") != null
                ? ((Double) conv.get("unread_count")).intValue() : 0;
        int userId = conv.get("user_id") != null
                ? ((Double) conv.get("user_id")).intValue() : -1;

        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(px(14), px(12), px(14), px(12));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ripple());

        TextView av = new TextView(requireContext());
        av.setText(getInitials(fullName));
        av.setTextColor(Color.WHITE);
        av.setTextSize(13);
        av.setTypeface(null, Typeface.BOLD);
        av.setGravity(android.view.Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(avatarColors[idx % avatarColors.length]);
        av.setBackground(circle);
        LinearLayout.LayoutParams avP =
                new LinearLayout.LayoutParams(px(40), px(40));
        avP.setMarginEnd(px(12));
        av.setLayoutParams(avP);

        LinearLayout info = new LinearLayout(requireContext());
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvName = new TextView(requireContext());
        tvName.setText(fullName);
        tvName.setTextColor(Color.parseColor("#1B3A52"));
        tvName.setTextSize(13);
        tvName.setTypeface(null, unread > 0 ? Typeface.BOLD : Typeface.NORMAL);

        TextView tvPreview = new TextView(requireContext());
        tvPreview.setText(lastMessage != null ? lastMessage : "Aucun message");
        tvPreview.setTextColor(Color.parseColor(unread > 0 ? "#1B3A52" : "#4A7C94"));
        tvPreview.setTextSize(11);
        tvPreview.setTypeface(null, unread > 0 ? Typeface.BOLD : Typeface.NORMAL);
        tvPreview.setMaxLines(1);
        tvPreview.setEllipsize(android.text.TextUtils.TruncateAt.END);

        info.addView(tvName);
        info.addView(tvPreview);

        LinearLayout right = new LinearLayout(requireContext());
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL);

        TextView tvTime = new TextView(requireContext());
        tvTime.setTextColor(Color.parseColor("#4A7C94"));
        tvTime.setTextSize(10);
        tvTime.setText(formatTime(conv.get("last_sent_at")));

        right.addView(tvTime);

        if (unread > 0) {
            View dot = new View(requireContext());
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(Color.parseColor("#DC2626"));
            dot.setBackground(dotBg);
            LinearLayout.LayoutParams dotP =
                    new LinearLayout.LayoutParams(px(8), px(8));
            dotP.topMargin = px(6);
            dotP.gravity = android.view.Gravity.END;
            dot.setLayoutParams(dotP);
            right.addView(dot);
        }

        row.addView(av);
        row.addView(info);
        row.addView(right);

        final int fUserId = userId;
        final String fName = fullName;
        final int fColor = avatarColors[idx % avatarColors.length];
        row.setOnClickListener(v -> openConversation(fUserId, fName, fColor));

        return row;
    }

    private View buildAlertCard(com.linkdelivery.app.api.models.Alert a) {
        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(14), px(12), px(14), px(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, px(10));
        card.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#FEE2E2"));
        bg.setCornerRadius(px(16));
        bg.setStroke(px(2), Color.parseColor("#FECACA"));
        card.setBackground(bg);

        String delivererInfo = "";
        if (a.alertType != null) delivererInfo = "⚠️ " + a.alertType;

        TextView tvTitle = new TextView(requireContext());
        tvTitle.setText(delivererInfo);
        tvTitle.setTextColor(Color.parseColor("#B91C1C"));
        tvTitle.setTextSize(13);
        tvTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        titleP.setMargins(0, 0, 0, px(4));
        tvTitle.setLayoutParams(titleP);

        TextView tvDesc = new TextView(requireContext());
        tvDesc.setText(a.description != null ? a.description : "");
        tvDesc.setTextColor(Color.parseColor("#7F1D1D"));
        tvDesc.setTextSize(12);
        tvDesc.setTypeface(null, Typeface.BOLD);

        TextView tvTime = new TextView(requireContext());
        tvTime.setText(a.sentAt != null
                ? a.sentAt.substring(0, 10) : "");
        tvTime.setTextColor(Color.parseColor("#B91C1C"));
        tvTime.setTextSize(10);
        LinearLayout.LayoutParams timeP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        timeP.topMargin = px(6);
        tvTime.setLayoutParams(timeP);

        com.google.android.material.button.MaterialButton btnResolve =
                new com.google.android.material.button.MaterialButton(
                        requireContext(),
                        null,
                        com.google.android.material.R.style.Widget_MaterialComponents_Button_TextButton
                );
        btnResolve.setText("✅ Marquer résolu");
        btnResolve.setTextColor(Color.parseColor("#047857"));
        btnResolve.setTextSize(11);
        final int alertId = a.alertId;
        btnResolve.setOnClickListener(v -> resolveAlert(alertId));

        card.addView(tvTitle);
        card.addView(tvDesc);
        card.addView(tvTime);
        card.addView(btnResolve);
        return card;
    }

    private void resolveAlert(int alertId) {
        ApiClient.getService()
                .resolveAlert("Bearer " + session.getToken(), alertId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(),
                                "✅ Alerte résolue", Toast.LENGTH_SHORT).show();
                        loadAlerts();
                    }
                    @Override
                    public void onFailure(Call<Map<String, Object>> call,
                                          Throwable t) {}
                });
    }

    private void openConversation(int userId, String name, int color) {
        Bundle args = new Bundle();
        args.putInt("user_id", userId);
        args.putString("user_name", name);
        args.putInt("user_color", color);
        ConversationFragment f = new ConversationFragment();
        f.setArguments(args);
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private String formatTime(Object sentAt) {
        if (sentAt == null) return "";
        try {
            String s = sentAt.toString();
            if (s.length() >= 16) return s.substring(11, 16);
        } catch (Exception e) {}
        return "";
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

    private int px(int dp) {
        return Math.round(dp * requireContext().getResources()
                .getDisplayMetrics().density);
    }
}
