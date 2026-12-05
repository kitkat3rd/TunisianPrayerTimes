package com.tunisianprayertimes.remembrance

import android.content.Context

/** The browsing deck continues across days, independently of the reminder schedule. */
internal class AdviceBrowsingSession(context: Context, private val epochDay: Long) {
    private val prefs = context.getSharedPreferences("advice_browsing", Context.MODE_PRIVATE)
    private val catalogue = AdviceCatalogue.get(context)
    private val cards = catalogue.rotation.associateBy { it.id }
    private var order: List<String>
    private var position: Int

    init {
        val savedOrder = prefs.getString("order", null)?.split(',').orEmpty()
        val savedPosition = prefs.getInt("position", 0)
        if (savedPosition in savedOrder.indices && savedOrder.size == cards.size &&
            savedOrder.toSet() == cards.keys
        ) {
            order = savedOrder
            position = savedPosition
            if (prefs.getLong("day", Long.MIN_VALUE) != epochDay) advance()
        } else {
            order = catalogue.featured.shuffled().map { it.id } + catalogue.regular.shuffled().map { it.id }
            position = 0
            save()
        }
    }

    val current: AdviceCard
        get() {
            restorePosition()
            return cards.getValue(order[position])
        }

    fun advance(): AdviceCard {
        restorePosition()
        if (position == order.lastIndex) {
            val last = order[position]
            val shuffled = cards.keys.shuffled()
            order = if (shuffled.first() == last) shuffled.drop(1) + last else shuffled
            position = 0
        } else {
            position++
        }
        save()
        return cards.getValue(order[position])
    }

    // The in-app browser and an old notification can use the same deck.
    private fun restorePosition() {
        val savedOrder = prefs.getString("order", null)?.split(',') ?: return
        val savedPosition = prefs.getInt("position", 0)
        if (savedPosition !in savedOrder.indices || savedOrder[savedPosition] !in cards) return
        order = savedOrder
        position = savedPosition
    }

    private fun save() {
        prefs.edit()
            .putLong("day", epochDay)
            .putString("order", order.joinToString(","))
            .putInt("position", position)
            .apply()
    }
}
