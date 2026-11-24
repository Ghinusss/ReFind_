package com.example.refind

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

class MainActivity : AppCompatActivity() {

    private var selectedCategory = "All"
    private var query = ""
    private lateinit var container: LinearLayout
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val ucId = intent.getStringExtra("ucId") ?: "20-0142-123"
        findViewById<TextView>(R.id.tvUcId).text = "UC ID: $ucId"
        findViewById<TextView>(R.id.tvLostCount).text = SampleData.lostCount.toString()
        findViewById<TextView>(R.id.tvFoundCount).text = SampleData.foundCount.toString()

        container = findViewById(R.id.recentContainer)
        tvEmpty = findViewById(R.id.tvEmpty)

        // Report buttons
        findViewById<View>(R.id.btnReportLost).setOnClickListener { openReport("lost") }
        findViewById<View>(R.id.btnReportFound).setOnClickListener { openReport("found") }

        // Stat cards and "See all"
        findViewById<View>(R.id.cardLost).setOnClickListener { openList("lost") }
        findViewById<View>(R.id.cardFound).setOnClickListener { openList("found") }
        findViewById<View>(R.id.tvSeeAll).setOnClickListener { openList("lost") }

        // Category chips
        findViewById<ChipGroup>(R.id.chipGroup).setOnCheckedStateChangeListener { group, ids ->
            selectedCategory = if (ids.isEmpty()) "All"
            else group.findViewById<Chip>(ids[0]).text.toString()
            renderRecent()
        }

        // Search
        findViewById<EditText>(R.id.etSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s.toString().trim()
                renderRecent()
            }
        })

        // Bottom navigation (returning false keeps "Home" highlighted)
        findViewById<BottomNavigationView>(R.id.bottomNav).setOnItemSelectedListener {
            when (it.itemId) {
                R.id.nav_lost -> { openList("lost"); false }
                R.id.nav_found -> { openList("found"); false }
                else -> true
            }
        }

        renderRecent()
    }

    private fun renderRecent() {
        container.removeAllViews()
        val filtered = SampleData.items.filter {
            (selectedCategory == "All" || it.category == selectedCategory) &&
                (query.isEmpty() || it.name.contains(query, ignoreCase = true))
        }.take(5)

        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        filtered.forEach { item ->
            addReportCard(layoutInflater, container, item) {
                val i = Intent(this, ItemDetailActivity::class.java)
                i.putExtra("index", SampleData.items.indexOf(item))
                startActivity(i)
            }
        }
    }

    private fun openReport(type: String) {
        startActivity(Intent(this, ReportItemActivity::class.java).putExtra("type", type))
    }

    private fun openList(type: String) {
        startActivity(Intent(this, ItemListActivity::class.java).putExtra("type", type))
    }
}
