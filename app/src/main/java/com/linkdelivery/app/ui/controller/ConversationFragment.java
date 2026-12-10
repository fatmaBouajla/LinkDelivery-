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
import androidx.fragment.app.Fragment;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.api.models.Alert;
import com.linkdelivery.app.api.models.Message;
import com.linkdelivery.app.utils.SessionManager;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ConversationFragment extends Fragment {
    private SessionManager session;
    private int otherUserId;
    private String otherUserName;
    private int otherUserColor;
    private LinearLayout llMessages;
    private ScrollView scrollMessages;
    private EditText etInput;
    private View btnSend;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pollRunnable;
    private static final int POLL_INTERVAL = 3000;

    private static class ChatItem {
        static final int TYPE_MESSAGE = 0;
        static final int TYPE_ALERT   = 1;
        int type;
        Message message;
        com.linkdelivery.app.api.models.Alert alert;
        long timestamp;

        static ChatItem fromMessage(Message m) {
            ChatItem item = new ChatItem();
            item.type      = TYPE_MESSAGE;
            item.message   = m;
            item.timestamp = parseTimeSafe(m.sentAt);
            return item;
        }

        static ChatItem fromAlert(com.linkdelivery.app.api.models.Alert a) {
            ChatItem item = new ChatItem();
            item.type      = TYPE_ALERT;
            item.alert     = a;
            item.timestamp = parseTimeSafe(a.sentAt);
            return item;
        }

        static long parseTimeSafe(String s) {
            if (s == null || s.isEmpty()) return System.currentTimeMillis();

            try {
                String clean = s;
                if (clean.contains("T")) clean = clean.replace('T', ' ');
                if (clean.contains("Z")) clean = clean.replace("Z", "");
                if (clean.contains(".")) clean = clean.substring(0, clean.indexOf("."));

                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(
                        "yyyy-MM-dd HH:mm:ss", java.util.Locale.FRENCH);
                Date date = sdf.parse(clean);
                return date != null ? date.getTime() : System.currentTimeMillis();
            } catch (Exception e) {
                return System.currentTimeMillis();
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_conversation, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        if (getArguments() != null) {
            otherUserId    = getArguments().getInt("user_id", -1);
            otherUserName  = getArguments().getString("user_name", "");
            otherUserColor = getArguments().getInt("user_color", Color.parseColor("#2563EB"));
        }

        llMessages     = view.findViewById(R.id.llMessages);
        scrollMessages = view.findViewById(R.id.scrollMessages);
        etInput        = view.findViewById(R.id.etMessageInput);
        btnSend        = view.findViewById(R.id.btnSend);

        ((TextView) view.findViewById(R.id.tvConvName)).setText(otherUserName);
        TextView tvAvatar = view.findViewById(R.id.tvConvAvatar);
        tvAvatar.setText(getInitials(otherUserName));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(otherUserColor);
        tvAvatar.setBackground(circle);

        view.findViewById(R.id.btnBackConv).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager().popBackStack());
        view.findViewById(R.id.btnCallConv).setOnClickListener(v ->
                Toast.makeText(requireContext(), "Appel " + otherUserName, Toast.LENGTH_SHORT).show());

        view.findViewById(R.id.quickMsg1).setOnClickListener(v ->
                etInput.setText("Priorité absolue sur cette commande"));
        view.findViewById(R.id.quickMsg2).setOnClickListener(v ->
                etInput.setText("Donne-moi ta position GPS"));
        view.findViewById(R.id.quickMsg3).setOnClickListener(v ->
                etInput.setText("Appelle le client maintenant"));

        btnSend.setOnClickListener(v -> sendMessage());

        loadMessages();
        startPolling();
    }

    private void startPolling() {
        pollRunnable = new Runnable() {
            @Override public void run() {
                if (!isAdded()) return;
                loadMessages();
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

    private void loadMessages() {
        ApiClient.getService()
                .getMessages("Bearer " + session.getToken(), otherUserId)
                .enqueue(new Callback<List<Message>>() {
                    @Override
                    public void onResponse(Call<List<Message>> call,
                                           Response<List<Message>> response) {
                        if (!isAdded() || !response.isSuccessful()
                                || response.body() == null) return;
                        final List<Message> messages = response.body();
                        ApiClient.getService()
                                .getAlertsOfUser("Bearer " + session.getToken(), otherUserId)
                                .enqueue(new Callback<List<com.linkdelivery.app.api.models.Alert>>() {
                                    @Override
                                    public void onResponse(
                                            Call<List<com.linkdelivery.app.api.models.Alert>> c,
                                            Response<List<com.linkdelivery.app.api.models.Alert>> r) {
                                        if (!isAdded()) return;
                                        List<com.linkdelivery.app.api.models.Alert> alerts =
                                                (r.isSuccessful() && r.body() != null)
                                                        ? r.body() : new ArrayList<>();
                                        renderAll(messages, alerts);
                                    }
                                    @Override
                                    public void onFailure(
                                            Call<List<com.linkdelivery.app.api.models.Alert>> c,
                                            Throwable t) {
                                        renderAll(messages, new ArrayList<>());
                                    }
                                });
                    }
                    @Override
                    public void onFailure(Call<List<Message>> call, Throwable t) {}
                });
    }

    private void renderAll(List<Message> messages,
                           List<com.linkdelivery.app.api.models.Alert> alerts) {
        llMessages.removeAllViews();

        TextView dateSep = new TextView(requireContext());
        dateSep.setText("Messages");
        dateSep.setTextColor(Color.parseColor("#4A7C94"));
        dateSep.setTextSize(10);
        dateSep.setTypeface(null, Typeface.BOLD);
        dateSep.setGravity(android.view.Gravity.CENTER);
        dateSep.setPadding(px(12), px(4), px(12), px(4));
        GradientDrawable sepBg = new GradientDrawable();
        sepBg.setCornerRadius(px(100));
        sepBg.setColor(Color.parseColor("#F7FAFC"));
        sepBg.setStroke(px(1), Color.parseColor("#CBD8E0"));
        dateSep.setBackground(sepBg);
        LinearLayout.LayoutParams sepP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        sepP.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        sepP.setMargins(0, 0, 0, px(12));
        dateSep.setLayoutParams(sepP);
        llMessages.addView(dateSep);

        List<ChatItem> items = new ArrayList<>();
        for (Message m : messages) items.add(ChatItem.fromMessage(m));
        for (com.linkdelivery.app.api.models.Alert a : alerts) items.add(ChatItem.fromAlert(a));

        Collections.sort(items, (a, b) -> Long.compare(a.timestamp, b.timestamp));

        for (ChatItem item : items) {
            if (item.type == ChatItem.TYPE_MESSAGE)
                llMessages.addView(buildMessageBubble(item.message));
            else
                llMessages.addView(buildAlertBubble(item.alert));
        }

        scrollMessages.post(() -> scrollMessages.fullScroll(View.FOCUS_DOWN));
    }

    private View buildAlertBubble(Alert alert) {
        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.HORIZONTAL);
        wrapper.setGravity(Gravity.START);

        LinearLayout.LayoutParams wP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        wP.setMargins(0, 0, 0, px(8));
        wrapper.setLayoutParams(wP);

        LinearLayout bubble = new LinearLayout(requireContext());
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(px(16), px(12), px(16), px(12));
        bubble.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#FEE2E2"));
        bg.setStroke(px(2), Color.parseColor("#FECACA"));
        bg.setCornerRadii(new float[]{
                px(18), px(18), px(18), px(18), px(18), px(18), px(6), px(6)});
        bubble.setBackground(bg);

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText("⚠️ " + otherUserName + " — URGENCE");
        tvLabel.setTextColor(Color.parseColor("#B91C1C"));
        tvLabel.setTextSize(11);
        tvLabel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lP.setMargins(0, 0, 0, px(4));
        tvLabel.setLayoutParams(lP);
        bubble.addView(tvLabel);

        if (alert.orderNumber != null && !alert.orderNumber.isEmpty()) {
            TextView tvOrder = new TextView(requireContext());
            tvOrder.setText("📦 " + alert.orderNumber);
            tvOrder.setTextColor(Color.parseColor("#B91C1C"));
            tvOrder.setTextSize(12);
            tvOrder.setTypeface(null, Typeface.BOLD);
            bubble.addView(tvOrder);
        }

        TextView tvType = new TextView(requireContext());
        tvType.setText(alert.alertType != null ? alert.alertType : "");
        tvType.setTextColor(Color.parseColor("#7F1D1D"));
        tvType.setTextSize(13);
        tvType.setTypeface(null, Typeface.BOLD);
        bubble.addView(tvType);

        if (alert.description != null && !alert.description.isEmpty()) {
            TextView tvDesc = new TextView(requireContext());
            tvDesc.setText(alert.description);
            tvDesc.setTextColor(Color.parseColor("#991B1B"));
            tvDesc.setTextSize(12);
            tvDesc.setSingleLine(false);
            bubble.addView(tvDesc);
        }

        TextView tvTime = new TextView(requireContext());
        String t = alert.sentAt != null && alert.sentAt.length() >= 16
                ? alert.sentAt.substring(11, 16) : "";
        tvTime.setText(t);
        tvTime.setTextColor(Color.parseColor("#B91C1C"));
        tvTime.setTextSize(10);

        LinearLayout.LayoutParams tP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tP.topMargin = px(4);
        tP.gravity = Gravity.END;
        tvTime.setLayoutParams(tP);
        bubble.addView(tvTime);

        wrapper.addView(bubble);
        return wrapper;
    }

    private View buildMessageBubble(Message msg) {
        boolean isMine = msg.isMine;

        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.HORIZONTAL);
        wrapper.setGravity(isMine ? Gravity.END : Gravity.START);

        LinearLayout.LayoutParams wP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        wP.setMargins(0, 0, 0, px(8));
        wrapper.setLayoutParams(wP);

        LinearLayout bubble = new LinearLayout(requireContext());
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(px(16), px(12), px(16), px(12));
        bubble.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        GradientDrawable bubbleBg = new GradientDrawable();
        if (isMine) {
            bubbleBg.setColor(Color.parseColor("#1B3A52"));
            bubbleBg.setCornerRadii(new float[]{
                    px(18), px(18), px(6), px(6), px(18), px(18), px(18), px(18)});
        } else {
            bubbleBg.setColor(Color.WHITE);
            bubbleBg.setStroke(px(1), Color.parseColor("#CBD8E0"));
            bubbleBg.setCornerRadii(new float[]{
                    px(18), px(18), px(18), px(18), px(18), px(18), px(6), px(6)});
        }
        bubble.setBackground(bubbleBg);

        TextView tvSender = new TextView(requireContext());
        tvSender.setText(isMine ? "Vous" : otherUserName);
        tvSender.setTextColor(isMine
                ? Color.parseColor("#90B4C8")
                : Color.parseColor("#4A7C94"));
        tvSender.setTextSize(11);
        tvSender.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams sP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        sP.setMargins(0, 0, 0, px(4));
        tvSender.setLayoutParams(sP);

        TextView tvContent = new TextView(requireContext());
        tvContent.setText(msg.content);
        tvContent.setTextColor(isMine ? Color.WHITE : Color.parseColor("#0B1D2E"));
        tvContent.setTextSize(14);
        tvContent.setTypeface(null, Typeface.NORMAL);
        tvContent.setSingleLine(false);

        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        contentParams.setMargins(0, 0, 0, px(4));
        tvContent.setLayoutParams(contentParams);

        TextView tvTime = new TextView(requireContext());
        String timeStr = msg.sentAt != null && msg.sentAt.length() >= 16
                ? msg.sentAt.substring(11, 16) : "";
        tvTime.setText(isMine ? timeStr + " ✓✓" : timeStr);
        tvTime.setTextColor(isMine
                ? Color.parseColor("#88AABBCC")
                : Color.parseColor("#4A7C94"));
        tvTime.setTextSize(10);

        LinearLayout.LayoutParams tP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tP.topMargin = px(4);
        tP.gravity = Gravity.END;
        tvTime.setLayoutParams(tP);

        bubble.addView(tvSender);
        bubble.addView(tvContent);
        bubble.addView(tvTime);
        wrapper.addView(bubble);
        return wrapper;
    }

    private void sendMessage() {
        String content = etInput.getText().toString().trim();
        if (content.isEmpty()) return;
        Map<String, Object> body = new HashMap<>();
        body.put("receiver_id", otherUserId);
        body.put("content", content);
        etInput.setText("");
        ApiClient.getService()
                .sendMessage("Bearer " + session.getToken(), body)
                .enqueue(new Callback<Message>() {
                    @Override
                    public void onResponse(Call<Message> call, Response<Message> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful()) loadMessages();
                    }
                    @Override
                    public void onFailure(Call<Message> call, Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Erreur envoi", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] p = name.trim().split(" ");
        if (p.length >= 2) return ("" + p[0].charAt(0) + p[1].charAt(0)).toUpperCase();
        return ("" + p[0].charAt(0)).toUpperCase();
    }

    private int px(int dp) {
        return Math.round(dp * requireContext().getResources().getDisplayMetrics().density);
    }
}
