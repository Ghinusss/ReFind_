
package com.example.refind;

import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextInputLayout tilSchoolId, tilEmail, tilPassword;
    private TextInputEditText etSchoolId, etEmail, etPassword;
    private MaterialCheckBox cbRemember;

    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        if (Session.isRemembered(this)) {
            openHome();
            return;
        }

        UiHelper.setupEdgeToEdge(this, false);
        setContentView(R.layout.activity_login);

        ViewGroup root = findViewById(R.id.loginRoot);
        UiHelper.padTopForStatusBar(root);
        UiHelper.padBottomForNavBar(root.getChildAt(0));

        tilSchoolId = findViewById(R.id.tilSchoolId);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);

        etSchoolId = findViewById(R.id.etSchoolId);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        cbRemember = findViewById(R.id.cbRemember);

        findViewById(R.id.btnLogin).setOnClickListener(v -> login());

        findViewById(R.id.tvRegister).setOnClickListener(v ->
                startActivity(new Intent(this, RegistrationActivity.class)));

        findViewById(R.id.tvForgotPassword).setOnClickListener(v ->
                showForgotPassword());
    }

    private void login() {

        String schoolId = value(etSchoolId);
        String email = value(etEmail).toLowerCase(java.util.Locale.ROOT);
        String password = value(etPassword);

        boolean valid = true;

        tilSchoolId.setError(
                schoolId.matches("\\d{2}-\\d{4}-\\d{3}")
                        ? null : "Use format 24-5441-751");

        if (!schoolId.matches("\\d{2}-\\d{4}-\\d{3}")) {
            valid = false;
        }

        boolean validEmail =
                android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
                        && email.endsWith("@gmail.com");

        tilEmail.setError(validEmail ? null : "Enter a valid Gmail address");

        if (!validEmail) {
            valid = false;
        }

        tilPassword.setError(
                password.isEmpty() ? "Enter your password" : null);

        if (password.isEmpty()) {
            valid = false;
        }

        if (!valid) return;

        final boolean remember = cbRemember.isChecked();

        findViewById(R.id.btnLogin).setEnabled(false);

        io.execute(() -> {

            boolean sessionStarted = false;

            try {

                // 1. Authenticate Gmail and password with Firebase.
                AuthApi.AuthResult result = AuthApi.login(email, password);

                // 2. Require Gmail verification.
                if (!AuthApi.isEmailVerified(result.idToken)) {
                    try { AuthApi.sendEmailVerification(result.idToken); } catch (Exception ignored) { }
                    throw new Exception("EMAIL_NOT_VERIFIED");
                }

                // 3. Temporarily establish the Firebase session
                // so Firestore can retrieve this user's profile.
                Session.login(
                        this,
                        "",
                        result.email,
                        result.uid,
                        result.idToken,
                        result.refreshToken,
                        result.expiresIn,
                        remember
                );

                sessionStarted = true;

                // 4. Retrieve the School ID saved under this Firebase UID.
                String registeredSchoolId =
                        FirestoreApi.getUserUcId(this);

                // 5. Compare the entered School ID with the profile.
                if (registeredSchoolId.isEmpty()) {
                    throw new Exception("USER_PROFILE_NOT_FOUND");
                }

                if (!registeredSchoolId.equals(schoolId)) {
                    throw new Exception("SCHOOL_ID_MISMATCH");
                }

                // 6. Save the verified School ID in the session.
                Session.setUcId(this, registeredSchoolId);

                runOnUiThread(() -> {
                    if (isFinishing()) return;

                    Toast.makeText(
                            this,
                            "Welcome back!",
                            Toast.LENGTH_SHORT
                    ).show();

                    openHome();
                });

            } catch (Exception e) {

                if (sessionStarted) {
                    Session.logout(this);
                }

                runOnUiThread(() -> {
                    if (isFinishing()) return;

                    findViewById(R.id.btnLogin).setEnabled(true);

                    Toast.makeText(
                            this,
                            friendlyAuthError(e),
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        });
    }

    private void showForgotPassword() {

        android.widget.EditText input =
                new android.widget.EditText(this);

        input.setSingleLine(true);

        input.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT |
                        android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );

        input.setHint("student@gmail.com");

        int pad = (int) (
                20 * getResources().getDisplayMetrics().density
        );

        android.widget.FrameLayout wrap =
                new android.widget.FrameLayout(this);

        wrap.setPadding(pad, 0, pad, 0);
        wrap.addView(input);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Reset password")
                .setMessage("Enter the Gmail address registered to your School ID.")
                .setView(wrap)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send reset link", (dialog, which) -> {

                    String email = input.getText().toString()
                            .trim()
                            .toLowerCase(java.util.Locale.ROOT);

                    if (!email.matches("^[a-z0-9._%+-]+@gmail\\.com$")) {                        Toast.makeText(
                                this,
                                "Enter a valid @gmail.com address.",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    io.execute(() -> {
                        try {

                            AuthApi.sendPasswordReset(email);

                            runOnUiThread(() -> Toast.makeText(
                                    this,
                                    "Password reset link sent",
                                    Toast.LENGTH_LONG
                            ).show());

                        } catch (Exception e) {

                            runOnUiThread(() -> Toast.makeText(
                                    this,
                                    "Could not send the reset email. Check the Gmail address and try again.",
                                    Toast.LENGTH_LONG
                            ).show());
                        }
                    });
                })
                .show();
    }

    static String friendlyAuthError(Exception e) {

        String m = e.getMessage() == null ? "" : e.getMessage();

        if (m.contains("EMAIL_NOT_VERIFIED")) {
            return "Please verify your Gmail first. Check your inbox and click the verification link.";
        }

        if (m.contains("SCHOOL_ID_MISMATCH")) {
            return "The School ID does not belong to this Gmail account.";
        }

        if (m.contains("EMAIL_NOT_FOUND")
                || m.contains("INVALID_LOGIN_CREDENTIALS")
                || m.contains("INVALID_PASSWORD")) {
            return "Incorrect Gmail or password.";
        }

        if (m.contains("USER_DISABLED")) {
            return "This account has been disabled.";
        }

        if (m.contains("TOO_MANY_ATTEMPTS_TRY_LATER")) {
            return "Too many attempts. Please try again later.";
        }

        if (m.contains("INVALID_EMAIL")) {
            return "Please enter a valid Gmail address.";
        }

        if (m.contains("WEAK_PASSWORD")) {
            return "Password must contain at least 6 characters.";
        }

        if (m.contains("EMAIL_EXISTS")) {
            return "This Gmail is already registered.";
        }

        if (m.contains("USER_PROFILE_NOT_FOUND")) {
            return "User Unidentified";
        }

        return "Authentication failed. Check your internet connection";
    }

    private static String value(TextInputEditText e) {
        return e.getText() == null
                ? ""
                : e.getText().toString().trim();
    }

    private void openHome() {
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
