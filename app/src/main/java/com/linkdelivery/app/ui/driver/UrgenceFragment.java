package com.linkdelivery.app.ui.driver;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import com.linkdelivery.app.R;
import com.linkdelivery.app.api.ApiClient;
import com.linkdelivery.app.utils.SessionManager;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UrgenceFragment extends Fragment {
    private SessionManager session;
    private int deliveryId;
    private String orderNumber;
    private String selectedType = "";
    private LinearLayout llTypes;
    private EditText etDesc;

    private final String[] alertTypes = {
            "📞 Ne répond pas",
            "📍 Adresse erronée",
            "🚪 Accès impossible",
            "🚗 Panne véhicule",
            "⚠️ Autre problème"
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_urgence, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        if (getArguments() != null) {
            deliveryId  = getArguments().getInt("delivery_id", -1);
            orderNumber = getArguments().getString("order_number", "");
        }

        ((TextView) view.findViewById(R.id.tvAvatarUrgence))
                .setText(getInitials(session.getFullName()));

        ((TextView) view.findViewById(R.id.tvUrgenceOrder))
                .setText(orderNumber.isEmpty() ? "Aucune commande" : orderNumber);

        llTypes = view.findViewById(R.id.llAlertTypes);
        etDesc  = view.findViewById(R.id.etUrgenceDesc);
        buildTypeButtons();

        view.findViewById(R.id.btnSendAlert).setOnClickListener(v -> sendAlert());
        view.findViewById(R.id.btnBackUrgence).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager().popBackStack());
    }

    private void buildTypeButtons() {
        llTypes.removeAllViews();
        for (String type : alertTypes) {
            TextView btn = new TextView(requireContext());
            btn.setText(type);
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
            setInactiveStyle(btn);

            btn.setOnClickListener(v -> {
                String wasSelected = selectedType;
                selectedType = type;

                if (wasSelected.equals(type)) {
                    selectedType = "";
                    setInactiveStyle(btn);
                    return;
                }

                for (int i = 0; i < llTypes.getChildCount(); i++) {
                    View c = llTypes.getChildAt(i);
                    if (c instanceof TextView) setInactiveStyle((TextView) c);
                }
                setActiveStyle(btn);
            });

            llTypes.addView(btn);
        }
    }

    private void setActiveStyle(TextView tv) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(100));
        bg.setColor(Color.parseColor("#DC2626"));
        tv.setBackground(bg);
        tv.setTextColor(Color.WHITE);
    }

    private void setInactiveStyle(TextView tv) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(100));
        bg.setColor(Color.parseColor("#F7FAFC"));
        bg.setStroke(px(1), Color.parseColor("#CBD8E0"));
        tv.setBackground(bg);
        tv.setTextColor(Color.parseColor("#1B3A52"));
    }

    private void sendAlert() {
        String desc = etDesc.getText().toString().trim();

        if (desc.isEmpty()) {
            Toast.makeText(requireContext(),
                    "Décrivez le problème", Toast.LENGTH_SHORT).show();
            return;
        }

        String typeToSend = selectedType.isEmpty()
                ? "Autre problème"
                : selectedType.replaceAll("^[^a-zA-Z]+", "");

        Map<String, Object> body = new HashMap<>();
        body.put("delivery_id",   deliveryId);
        body.put("alert_type",    typeToSend);
        body.put("description",   desc);
        body.put("location_name", "Position livreur");

        ApiClient.getService()
                .sendAlert("Bearer " + session.getToken(), body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful()) {
                            Toast.makeText(requireContext(),
                                    "🚨 Alerte envoyée au contrôleur !",
                                    Toast.LENGTH_LONG).show();
                            requireActivity().getSupportFragmentManager().popBackStack();
                            requireActivity().getSupportFragmentManager().popBackStack();
                        }
                    }
                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(),
                                "Erreur réseau", Toast.LENGTH_SHORT).show();
                    }
                });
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
