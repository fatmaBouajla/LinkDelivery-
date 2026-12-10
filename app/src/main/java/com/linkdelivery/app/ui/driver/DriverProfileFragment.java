package com.linkdelivery.app.ui.driver;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import com.linkdelivery.app.R;
import com.linkdelivery.app.utils.ChangePasswordHelper;
import com.linkdelivery.app.utils.SessionManager;

public class DriverProfileFragment extends Fragment {
    private SessionManager session;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_driver_profile,
                container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        String fullName = session.getFullName();
        String username = session.getUsername();
        String phone    = session.getPhone();
        String initials = getInitials(fullName);

        ((TextView) view.findViewById(R.id.tvAvatarDriverProfile))
                .setText(initials);
        ((TextView) view.findViewById(R.id.tvDriverAvatarLarge))
                .setText(initials);
        ((TextView) view.findViewById(R.id.tvDriverProfileName))
                .setText(fullName);
        ((TextView) view.findViewById(R.id.tvDriverProfilePhone))
                .setText("📞 " + (phone != null && !phone.isEmpty()
                        ? phone : "Non renseigné"));
        ((TextView) view.findViewById(R.id.tvDriverProfileUsername))
                .setText("🔑 Login : " + username);

        view.findViewById(R.id.btnDriverChangePassword).setOnClickListener(v ->
                ChangePasswordHelper.show(requireContext(), session));

        view.findViewById(R.id.btnDriverLogout).setOnClickListener(v ->
                ((DriverMainActivity) requireActivity()).logout());
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] p = name.trim().split(" ");
        if (p.length >= 2)
            return ("" + p[0].charAt(0) + p[1].charAt(0)).toUpperCase();
        return ("" + p[0].charAt(0)).toUpperCase();
    }
}
