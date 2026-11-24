package com.example.refind

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

data class ReportItem(
    val name: String,
    val category: String,
    val location: String,
    val time: String,
    val isLost: Boolean,
    val description: String
)

object SampleData {
    // "All" is only a filter chip, not a real category
    val categories = listOf("ID Cards", "Bags", "Wallets", "Keys", "Gadgets", "Others")

    fun emoji(category: String): String = when (category) {
        "ID Cards" -> "🪪"
        "Bags" -> "🎒"
        "Wallets" -> "👛"
        "Keys" -> "🔑"
        "Gadgets" -> "📱"
        else -> "📦"
    }

    val items = listOf(
        ReportItem("Student ID Card", "ID Cards", "Library, 2nd Floor", "2 hrs ago", true,
            "UC student ID with a blue lanyard. Last seen near the study area."),
        ReportItem("Black Backpack", "Bags", "CITCS Building, Room 204", "5 hrs ago", false,
            "Black backpack with a laptop sleeve inside. Turned in at the guard house."),
        ReportItem("Brown Wallet", "Wallets", "Cafeteria", "Yesterday", true,
            "Brown leather wallet with a few cards. Lost during lunch break."),
        ReportItem("Dorm Keys", "Keys", "Main Gate", "Yesterday", false,
            "Set of three keys with a red keychain. Found beside the gate."),
        ReportItem("Wireless Earbuds", "Gadgets", "Gymnasium", "2 days ago", true,
            "White earbuds in a charging case with a small scratch on the lid."),
        ReportItem("Umbrella", "Others", "Covered Court", "3 days ago", false,
            "Green foldable umbrella left on the bench."),
        ReportItem("Phone (Blue Case)", "Gadgets", "Admin Building", "3 days ago", true,
            "Phone with a blue case and a cracked screen protector."),
        ReportItem("Tote Bag", "Bags", "Chapel", "4 days ago", false,
            "Canvas tote bag with notebooks inside.")
    )

    val lostCount get() = items.count { it.isLost }
    val foundCount get() = items.count { !it.isLost }
}

/** Inflates one report card (item_report.xml) into [parent] and wires the click. */
fun addReportCard(
    inflater: LayoutInflater,
    parent: ViewGroup,
    item: ReportItem,
    onClick: () -> Unit
) {
    val card: View = inflater.inflate(R.layout.item_report, parent, false)
    card.findViewById<TextView>(R.id.tvEmoji).text = SampleData.emoji(item.category)
    card.findViewById<TextView>(R.id.tvName).text = item.name
    card.findViewById<TextView>(R.id.tvMeta).text = "${item.location} • ${item.time}"
    val badge = card.findViewById<TextView>(R.id.tvBadge)
    if (item.isLost) {
        badge.text = "LOST"
        badge.setBackgroundResource(R.drawable.bg_badge_lost)
        badge.setTextColor(parent.context.getColor(R.color.lost))
    } else {
        badge.text = "FOUND"
        badge.setBackgroundResource(R.drawable.bg_badge_found)
        badge.setTextColor(parent.context.getColor(R.color.found))
    }
    card.setOnClickListener { onClick() }
    parent.addView(card)
}
