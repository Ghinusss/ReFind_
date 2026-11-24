package com.example.refind

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ItemListActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_item_list)

        val showLost = intent.getStringExtra("type") != "found"
        findViewById<TextView>(R.id.tvListTitle).text = if (showLost) "Lost Items" else "Found Items"
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        val container = findViewById<LinearLayout>(R.id.listContainer)
        SampleData.items.forEachIndexed { index, item ->
            if (item.isLost == showLost) {
                addReportCard(layoutInflater, container, item) {
                    startActivity(
                        Intent(this, ItemDetailActivity::class.java).putExtra("index", index)
                    )
                }
            }
        }
    }
}
