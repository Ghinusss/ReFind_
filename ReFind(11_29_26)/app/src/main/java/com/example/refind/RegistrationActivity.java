package com.example.refind;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Creates an individual Firebase email/password account and a Firestore user profile. */
public class RegistrationActivity extends AppCompatActivity {
    private TextInputLayout tilName,tilUcId,tilEmail,tilPassword,tilConfirm;
    private TextInputEditText etName,etUcId,etEmail,etPassword,etConfirm;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    @Override protected void onCreate(Bundle b){super.onCreate(b);UiHelper.setupEdgeToEdge(this,false);setContentView(R.layout.activity_register);
        tilName=findViewById(R.id.tilName);tilUcId=findViewById(R.id.tilUcId);tilEmail=findViewById(R.id.tilEmail);
        tilPassword=findViewById(R.id.tilPassword);tilConfirm=findViewById(R.id.tilConfirm);
        etName=findViewById(R.id.etName);etUcId=findViewById(R.id.etUcId);etEmail=findViewById(R.id.etEmail);
        etPassword=findViewById(R.id.etPassword);etConfirm=findViewById(R.id.etConfirm);
        findViewById(R.id.btnCreateAccount).setOnClickListener(v->register());
        findViewById(R.id.tvBackToLogin).setOnClickListener(v->finish());
    }
    private void register(){String name=value(etName),uc=value(etUcId),email=value(etEmail),pass=value(etPassword),confirm=value(etConfirm);
        boolean valid=true;
        tilName.setError(name.isEmpty()?"Enter your full name":null);if(name.isEmpty())valid=false;
        boolean ucValid=uc.matches("\\d{2}-\\d{4}-\\d{3}");tilUcId.setError(ucValid?null:"Use format 24-5441-751");if(!ucValid)valid=false;
        boolean emailValid=android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
                && email.toLowerCase(java.util.Locale.ROOT).endsWith("@gmail.com");
        tilEmail.setError(emailValid?null:"Use a valid @gmail.com address");if(!emailValid)valid=false;
        tilPassword.setError(pass.length()>=6?null:"Use at least 6 characters");if(pass.length()<6)valid=false;
        tilConfirm.setError(pass.equals(confirm)?null:"Passwords do not match");if(!pass.equals(confirm))valid=false;
        if(!valid)return;
        findViewById(R.id.btnCreateAccount).setEnabled(false);
        io.execute(()->{boolean accountCreated=false;try{AuthApi.AuthResult auth=AuthApi.register(email,pass);
            accountCreated=true;Session.login(this,uc,auth.email,auth.uid,auth.idToken,auth.refreshToken,auth.expiresIn,true);
            FirestoreApi.createUserProfile(this,name,uc,auth.email);
            AuthApi.sendEmailVerification(auth.idToken);
            Session.logout(this); // don't auto-login before the Gmail is verified
            runOnUiThread(()->{
                if(isFinishing())return;
                Toast.makeText(this,"Account created. Check your Gmail to verify, then log in.",Toast.LENGTH_LONG).show();
                finish(); // back to the login screen
            });
            }catch(Exception e){final boolean created=accountCreated;runOnUiThread(()->{if(isFinishing())return;findViewById(R.id.btnCreateAccount).setEnabled(true);
                String message=created?"Your account was created, but your profile could not be saved. Check Firestore rules and try signing in.":MainActivity.friendlyAuthError(e);
                Toast.makeText(this,message,Toast.LENGTH_LONG).show();});}});
        }
    private static String value(TextInputEditText e){return e.getText()==null?"":e.getText().toString().trim();}
}
