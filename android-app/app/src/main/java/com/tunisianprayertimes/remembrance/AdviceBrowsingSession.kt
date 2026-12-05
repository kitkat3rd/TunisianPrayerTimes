package com.tunisianprayertimes.remembrance

import android.content.Context
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts

/** The shuffled browsing order for one day, independent of the reminder schedule. */
internal class AdviceBrowsingSession(context: Context, private val epochDay: Long) {
    private val prefs = context.getSharedPreferences("advice_browsing", Context.MODE_PRIVATE)
    private var order: List<String>
    private var position: Int

    init {
        val savedOrder = prefs.getString("order", null)?.split(',').orEmpty()
        val savedPosition = prefs.getInt("position", 0)
        if (prefs.getLong("day", Long.MIN_VALUE) == epochDay &&
            savedPosition in savedOrder.indices &&
            savedOrder.size == cards.size && savedOrder.toSet() == cards.keys
        ) {
            order = savedOrder
            position = savedPosition
        } else {
            order = shuffledOrder(DeathRemembranceTexts.forDay(epochDay).id)
            position = 0
        }
    }

    val current get() = cards.getValue(order[position])

    fun advance(): DeathRemembranceTexts.Remembrance {
        if (cards.size == 1) return current

        val edit = prefs.edit()
        if (position == order.lastIndex) {
            val first = cards.keys.filterNot { it == current.id }.random()
            order = shuffledOrder(first)
            position = 0
        } else {
            position++
        }
        edit.putLong("day", epochDay)
            .putString("order", order.joinToString(","))
            .putInt("position", position)
            .apply()
        return current
    }

    private fun shuffledOrder(first: String): List<String> =
        listOf(first) + cards.keys.filterNot { it == first }.shuffled()

    private companion object {
        val cards = DeathRemembranceTexts.ALL.associateBy { it.id }
    }
}
