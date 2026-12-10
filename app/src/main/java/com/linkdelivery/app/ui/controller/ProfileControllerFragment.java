package com.linkdelivery.app.ui.controller;

import android.os.Bundle;
import android.view.*;
import android.widget.*;

import androidx.annotation.*;
import androidx.fragment.app.Fragment;

import com.linkdelivery.app.R;
import com.linkdelivery.app.utils.ChangePasswordHelper;
import com.linkdelivery.app.utils.SessionManager;

public class ProfileControllerFragment extends Fragment {
    private SessionManager session;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile_controller,
                container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        String fullName = session.getFullName();
        String username = session.getUsername();
        String phone = session.getPhone();
        String initials = getInitials(fullName);

        ((TextView) view.findViewById(R.id.tvAvatarProfile)).setText(initials);

        ((TextView) view.findViewById(R.id.tvAvatarLarge)).setText(initials);

        ((TextView) view.findViewById(R.id.tvProfileName)).setText(fullName);

        ((TextView) view.findViewById(R.id.tvProfileEmail))
                .setText("📧 " + username + "@linkdelivery.tn");

        ((TextView) view.findViewById(R.id.tvProfilePhone))
                .setText("📞 " + (phone != null && !phone.isEmpty()
                        ? phone : "Non renseigné"));

        ((TextView) view.findViewById(R.id.tvProfileUsername))
                .setText("🔑 Login : " + username);

        view.findViewById(R.id.btnChangePassword).setOnClickListener(v ->
                ChangePasswordHelper.show(requireContext(), session));

        view.findViewById(R.id.btnLogout).setOnClickListener(v -> {
            session.logout();
            ((ControllerMainActivity) requireActivity()).logout();
        });
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] p = name.trim().split(" ");
        if (p.length >= 2)
            return ("" + p[0].charAt(0) + p[1].charAt(0)).toUpperCase();
        return ("" + p[0].charAt(0)).toUpperCase();
    }
}
