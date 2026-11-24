package com.example.refind

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class ReportItemActivity : AppCompatActivity() {

    private var photoUri: Uri? = null

    // Any image file can be picked; the app does not block image types
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            photoUri = uri
            val preview = findViewById<ImageView>(R.id.ivPreview)
            preview.setImageURI(uri)
            preview.visibility = View.VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report_item)

        val isLost = intent.getStringExtra("type") != "found"
        findViewById<TextView>(R.id.tvFormTitle).text =
            if (isLost) "Report Lost Item" else "Report Found Item"
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        val actCategory = findViewById<MaterialAutoCompleteTextView>(R.id.actCategory)
        actCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, SampleData.categories)
        )

        val tilName = findViewById<TextInputLayout>(R.id.tilName)
        val tilCategory = findViewById<TextInputLayout>(R.id.tilCategory)
        val tilLocation = findViewById<TextInputLayout>(R.id.tilLocation)
        val etName = findViewById<TextInputEditText>(R.id.etName)
        val etLocation = findViewById<TextInputEditText>(R.id.etLocation)

        findViewById<Button>(R.id.btnUpload).setOnClickListener { pickImage.launch("image/*") }

        findViewById<Button>(R.id.btnSubmit).setOnClickListener {
            val okName = etName.text.toString().isNotBlank()
            val okCat = actCategory.text.toString().isNotBlank()
            val okLoc = etLocation.text.toString().isNotBlank()
            tilName.error = if (okName) null else "Required"
            tilCategory.error = if (okCat) null else "Pick a category"
            tilLocation.error = if (okLoc) null else "Required"

            if (okName && okCat && okLoc) {
                Toast.makeText(this, "Report submitted. Thank you!", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}
