package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.auth.AuthService;
import com.aminio.medicare.model.User;
import com.google.android.material.textfield.TextInputEditText;

/** First-run flow: create the owner profile, then enter the app. */
public class OwnerSetupActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_setup);

        TextInputEditText first = findViewById(R.id.first_name);
        TextInputEditText last = findViewById(R.id.last_name);
        TextInputEditText user = findViewById(R.id.username);
        TextInputEditText pass = findViewById(R.id.password);
        Button create = findViewById(R.id.create_owner);

        create.setOnClickListener(v -> {
            try {
                AuthService auth = new AuthService(MedicareApp.get().services());
                User owner = auth.bootstrapOwner(
                        text(first), text(last), text(user), text(pass));
                Toast.makeText(this, "Welcome, " + owner.displayName(), Toast.LENGTH_SHORT).show();
                goMain();
            } catch (IllegalArgumentException e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    private void goMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
        finishAffinity();
    }
}
