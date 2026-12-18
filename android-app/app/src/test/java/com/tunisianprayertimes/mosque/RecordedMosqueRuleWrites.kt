package com.tunisianprayertimes.mosque

import android.app.NotificationManager
import android.service.notification.Condition
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowNotificationManager

/** Each state the app writes to its mosque rule, in order. Robolectric keeps no such record. */
@Implements(NotificationManager::class)
class RecordedMosqueRuleWrites : ShadowNotificationManager() {
    val states = mutableListOf<Boolean>()

    // Robolectric 4.18 has its own setAutomaticZenRuleState, which needs notification policy access and keeps only
    // the last state. This one records every write and does nothing else, as it did under 4.14.
    @Implementation(minSdk = 29)
    @Suppress("UNUSED_PARAMETER")
    override fun setAutomaticZenRuleState(id: String, condition: Condition) {
        if ("/silence/MOSQUE/" in condition.id.toString()) states += condition.state == Condition.STATE_TRUE
    }
}
