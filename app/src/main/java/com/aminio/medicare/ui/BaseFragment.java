package com.aminio.medicare.ui;

import androidx.fragment.app.Fragment;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.Services;
import com.aminio.medicare.model.User;

/** Convenience access to the app services and the signed-in profile. */
public abstract class BaseFragment extends Fragment {

    protected Services services() { return MedicareApp.get().services(); }

    protected User currentUser() {
        User u = services().session().current();
        if (u == null) {
            // Session lost (process restart). Send the user back to login.
            if (getActivity() != null) {
                getActivity().startActivity(
                        new android.content.Intent(requireContext(), LoginActivity.class)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));
                getActivity().finish();
            }
        }
        return u;
    }
}
