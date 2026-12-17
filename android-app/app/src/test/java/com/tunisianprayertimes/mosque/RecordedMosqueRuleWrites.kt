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

    @Implementation(minSdk = 29)
    @Suppress("UNUSED_PARAMETER")
    protected fun setAutomaticZenRuleState(id: String, condition: Condition) {
        if ("/silence/MOSQUE/" in condition.id.toString()) states += condition.state == Condition.STATE_TRUE
    }
}
