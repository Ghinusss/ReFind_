package com.example.refind

import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class ItemDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_item_detail)

        val item = SampleData.items[intent.getIntExtra("index", 0)]

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvEmoji).text = SampleData.emoji(item.category)
        findViewById<TextView>(R.id.tvName).text = item.name
        findViewById<TextView>(R.id.tvCategory).text = "🏷️  Category: ${item.category}"
        findViewById<TextView>(R.id.tvLocation).text = "📍  ${item.location}"
        findViewById<TextView>(R.id.tvTime).text = "🕒  Reported ${item.time}"
        findViewById<TextView>(R.id.tvDescription).text = item.description

        val badge = findViewById<TextView>(R.id.tvBadge)
        val action = findViewById<Button>(R.id.btnAction)
        if (item.isLost) {
            badge.text = "LOST"
            badge.setBackgroundResource(R.drawable.bg_badge_lost)
            badge.setTextColor(getColor(R.color.lost))
            action.text = "I found this item"
        } else {
            badge.text = "FOUND"
            badge.setBackgroundResource(R.drawable.bg_badge_found)
            badge.setTextColor(getColor(R.color.found))
            action.text = "This is mine"
        }

        action.setOnClickListener {
            Toast.makeText(
                this,
                "Request sent. The item stays unresolved until the other user confirms.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
