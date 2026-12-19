package com.tunisianprayertimes.tv.remote

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.SystemClock

/**
 * Local IPC for the authorized setup connection (adb). The person at the TV already gave that connection full control
 * when they pressed "Allow", so the installer phone is linked at once, without a second approval on the TV.
 */
class InstallerPairingProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        if (Binder.getCallingUid() != SHELL_UID) throw SecurityException("ADB shell required")
        return when (method) {
            "link" -> Bundle().apply {
                val hash = arg?.takeIf(CompanionProtocol::validSecret) ?: return Bundle.EMPTY
                val pairings = CompanionPairings.open(checkNotNull(context), SystemClock::elapsedRealtime)
                when (pairings.link(hash, extras?.getString("phone").orEmpty(), extras?.getString("device").orEmpty())) {
                    CompanionPairings.Link.LINKED -> putString("result", "linked")
                    CompanionPairings.Link.BANNED -> putString("result", "banned")
                    CompanionPairings.Link.FAILED -> Unit
                }
            }
            // The phone's management listener, once the display has started it for the linked phone.
            "endpoint" -> Bundle().apply {
                InstallerPairing.endpoint?.let { putString("endpoint", "${it.port}:${it.pin}") }
            }
            else -> Bundle.EMPTY
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    private companion object {
        const val SHELL_UID = 2000
    }
}

/** The listener that approved phones reach, published for the setup connection. */
internal object InstallerPairing {
    @Volatile var endpoint: CompanionHost.Endpoint? = null
}
