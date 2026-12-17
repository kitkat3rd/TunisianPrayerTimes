package com.tunisianprayertimes.mosque

import android.os.Process
import android.util.Log
import com.tunisianprayertimes.BuildConfig
import org.json.JSONObject
import java.time.Instant

/**
 * One logcat line for scripts/device_checks/mosque_routes.py. Only the separate QA package sets
 * MOSQUE_DEVICE_TEST: the debug, daily and release builds write nothing, and no build keeps a file.
 */
internal inline fun mosqueQaEvent(event: String, fields: JSONObject.() -> Unit = {}) {
    if (!BuildConfig.MOSQUE_DEVICE_TEST) return
    Log.i("MosqueQa", JSONObject().put("time", Instant.now().toString()).put("pid", Process.myPid())
        .put("event", event).apply(fields).toString())
}
