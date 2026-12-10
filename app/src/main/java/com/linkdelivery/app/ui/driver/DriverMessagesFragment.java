package com.linkdelivery.app.ui.driver;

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
import com.linkdelivery.app.api.models.Message;
import com.linkdelivery.app.db.AppDatabase;
import com.linkdelivery.app.utils.SessionManager;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DriverMessagesFragment extends Fragment {
    private SessionManager session;
    private AppDatabase db;
    private LinearLayout llMessages;
    private ScrollView scrollMessages;
    private EditText etInput;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pollRunnable;
    private static final int POLL_INTERVAL = 3000;

    private int controllerId = -1;
    private String controllerName = "Contrôleur";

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
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", java.util.Locale.FRENCH);

            if (s == null || s.isEmpty()) {
                return System.currentTimeMillis();
            }

            try {
                String clean = s;

                if (clean.contains("T")) {
                    clean = clean.replace('T', ' ');
                }
                if (clean.contains("Z")) {
                    clean = clean.replace("Z", "");
                }
                if (clean.contains(".")) {
                    clean = clean.substring(0, clean.indexOf("."));
                }

                Date date = sdf.parse(clean);
                if (date != null) {
                    return date.getTime();
                }
            } catch (Exception e) {
            }

            return System.currentTimeMillis();
        }
    }
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_driver_messages, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());
        db      = AppDatabase.getInstance(requireContext());

        llMessages     = view.findViewById(R.id.llDriverMessages);
        scrollMessages = view.findViewById(R.id.scrollDriverMessages);
        etInput        = view.findViewById(R.id.etDriverMessageInput);

        ((TextView) view.findViewById(R.id.tvDriverMsgAvatar))
                .setText(getInitials(session.getFullName()));

        view.findViewById(R.id.btnDriverSend).setOnClickListener(v -> sendMessage());

        findControllerAndLoad();
        startPolling();
    }

    private void updateControllerHeader() {
        if (!isAdded() || getView() == null) return;
        ((TextView) getView().findViewById(R.id.tvControllerName)).setText(controllerName);
        ((TextView) getView().findViewById(R.id.tvControllerAvatar))
                .setText(getInitials(controllerName));
    }

    private void showNoControllerMessage() {
        if (!isAdded() || getView() == null) return;
        llMessages.removeAllViews();
        TextView tv = new TextView(requireContext());
        tv.setText("💡 Aucun contrôleur trouvé.\nVérifiez votre connexion réseau.");
        tv.setTextColor(Color.parseColor("#4A7C94"));
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setPadding(px(20), px(40), px(20), px(20));
        tv.setTextSize(13);
        tv.setTypeface(null, Typeface.BOLD);
        llMessages.addView(tv);
    }

    private void findControllerAndLoad() {
        ApiClient.getService()
                .getController("Bearer " + session.getToken())
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> r) {
                        if (!isAdded()) return;
                        if (r.isSuccessful() && r.body() != null) {
                            controllerId   = ((Double) r.body().get("user_id")).intValue();
                            controllerName = (String) r.body().get("full_name");
                            updateControllerHeader();
                            loadMessages();
                        } else {
                            showNoControllerMessage();
                        }
                    }
                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (!isAdded()) return;
                        showNoControllerMessage();
                    }
                });
    }

    private void startPolling() {
        pollRunnable = new Runnable() {
            @Override public void run() {
                if (!isAdded()) return;
                if (controllerId != -1) loadMessages();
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
        if (controllerId == -1) return;

        ApiClient.getService()
                .getMessages("Bearer " + session.getToken(), controllerId)
                .enqueue(new Callback<List<Message>>() {
                    @Override
                    public void onResponse(Call<List<Message>> call,
                                           Response<List<Message>> response) {
                        if (!isAdded() || !response.isSuccessful()
                                || response.body() == null) return;
                        final List<Message> messages = response.body();

                        ApiClient.getService()
                                .getMyAlerts("Bearer " + session.getToken())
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

        addDateSeparator();

        List<ChatItem> items = new ArrayList<>();
        for (Message m : messages) items.add(ChatItem.fromMessage(m));
        for (com.linkdelivery.app.api.models.Alert a : alerts) items.add(ChatItem.fromAlert(a));

        Collections.sort(items, (a, b) -> Long.compare(a.timestamp, b.timestamp));

        for (ChatItem item : items) {
            if (item.type == ChatItem.TYPE_MESSAGE)
                llMessages.addView(buildBubble(item.message));
            else
                llMessages.addView(buildAlertBubble(item.alert));
        }

        scrollMessages.post(() -> scrollMessages.fullScroll(View.FOCUS_DOWN));
    }

    private void addDateSeparator() {
    }

    private View buildAlertBubble(com.linkdelivery.app.api.models.Alert alert) {
        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.HORIZONTAL);
        wrapper.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams wP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        wP.setMargins(0, 0, 0, px(8));
        wrapper.setLayoutParams(wP);

        LinearLayout bubble = new LinearLayout(requireContext());
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(px(12), px(10), px(12), px(10));
        bubble.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#FEE2E2"));
        bg.setStroke(px(2), Color.parseColor("#FECACA"));
        bg.setCornerRadii(new float[]{
                px(14), px(14), px(4), px(4), px(14), px(14), px(14), px(14)});
        bubble.setBackground(bg);

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText("⚠️ ALERTE URGENTE");
        tvLabel.setTextColor(Color.parseColor("#B91C1C"));
        tvLabel.setTextSize(10);
        tvLabel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lP.setMargins(0, 0, 0, px(3));
        tvLabel.setLayoutParams(lP);
        bubble.addView(tvLabel);

        if (alert.orderNumber != null && !alert.orderNumber.isEmpty()) {
            TextView tvOrder = new TextView(requireContext());
            tvOrder.setText(alert.orderNumber);
            tvOrder.setTextColor(Color.parseColor("#B91C1C"));
            tvOrder.setTextSize(11);
            tvOrder.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams oP = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            oP.setMargins(0, 0, 0, px(3));
            tvOrder.setLayoutParams(oP);
            bubble.addView(tvOrder);
        }

        TextView tvType = new TextView(requireContext());
        tvType.setText(alert.alertType != null ? alert.alertType : "");
        tvType.setTextColor(Color.parseColor("#7F1D1D"));
        tvType.setTextSize(12);
        tvType.setTypeface(null, Typeface.BOLD);
        bubble.addView(tvType);

        if (alert.description != null && !alert.description.isEmpty()) {
            TextView tvDesc = new TextView(requireContext());
            tvDesc.setText(alert.description);
            tvDesc.setTextColor(Color.parseColor("#991B1B"));
            tvDesc.setTextSize(11);
            bubble.addView(tvDesc);
        }

        TextView tvTime = new TextView(requireContext());
        String t = alert.sentAt != null && alert.sentAt.length() >= 16
                ? alert.sentAt.substring(11, 16) : "";
        tvTime.setText(t + " ✓✓");
        tvTime.setTextColor(Color.parseColor("#B91C1C"));
        tvTime.setTextSize(9);
        LinearLayout.LayoutParams tP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tP.topMargin = px(4);
        tP.gravity = android.view.Gravity.END;
        tvTime.setLayoutParams(tP);
        bubble.addView(tvTime);

        wrapper.addView(bubble);
        return wrapper;
    }

    private View buildBubble(Message msg) {
        boolean isMine = msg.isMine;

        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.HORIZONTAL);
        wrapper.setGravity(isMine ? android.view.Gravity.END : android.view.Gravity.START);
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
        if (isMine) {
            bg.setColor(Color.parseColor("#065F46"));
            bg.setCornerRadii(new float[]{
                    px(18), px(18), px(6), px(6), px(18), px(18), px(18), px(18)});
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(px(1), Color.parseColor("#CBD8E0"));
            bg.setCornerRadii(new float[]{
                    px(18), px(18), px(18), px(18), px(18), px(18), px(6), px(6)});
        }
        bubble.setBackground(bg);

        TextView tvSender = new TextView(requireContext());
        tvSender.setText(isMine ? "Vous" : controllerName);
        tvSender.setTextColor(isMine ? Color.parseColor("#6EE7B7") : Color.parseColor("#4A7C94"));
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
        tvContent.setSingleLine(false);

        TextView tvTime = new TextView(requireContext());
        String t = msg.sentAt != null && msg.sentAt.length() >= 16
                ? msg.sentAt.substring(11, 16) : "";
        tvTime.setText(isMine ? t + " ✓✓" : t);
        tvTime.setTextColor(isMine ? Color.parseColor("#80FFFFFF") : Color.parseColor("#4A7C94"));
        tvTime.setTextSize(10);
        LinearLayout.LayoutParams tP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tP.topMargin = px(4);
        tP.gravity = android.view.Gravity.END;
        tvTime.setLayoutParams(tP);

        bubble.addView(tvSender);
        bubble.addView(tvContent);
        bubble.addView(tvTime);
        wrapper.addView(bubble);
        return wrapper;
    }

    private void sendMessage() {
        if (controllerId == -1) {
            Toast.makeText(requireContext(), "Contrôleur non trouvé", Toast.LENGTH_SHORT).show();
            return;
        }
        String content = etInput.getText().toString().trim();
        if (content.isEmpty()) return;
        Map<String, Object> body = new HashMap<>();
        body.put("receiver_id", controllerId);
        body.put("content",     content);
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
                    public void onFailure(Call<Message> call, Throwable t) {}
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
