package com.example.refind

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val tilUcId = findViewById<TextInputLayout>(R.id.tilUcId)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilPassword)
        val etUcId = findViewById<TextInputEditText>(R.id.etUcId)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)

        findViewById<Button>(R.id.btnLogin).setOnClickListener {
            val ucId = etUcId.text.toString().trim()
            val password = etPassword.text.toString()

            // UC ID format: 20-0142-123
            val validId = Regex("^\\d{2}-\\d{4}-\\d{3}$").matches(ucId)
            tilUcId.error = if (validId) null else "Use the format 20-0142-123"
            tilPassword.error = if (password.isNotEmpty()) null else "Enter your password"

            if (validId && password.isNotEmpty()) {
                val intent = Intent(this, MainActivity::class.java)
                intent.putExtra("ucId", ucId)
                startActivity(intent)
                finish()
            }
        }
    }
}
