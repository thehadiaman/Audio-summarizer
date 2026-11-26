package com.hadiaman.callsum.ui

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** Audio URIs delivered by "Share" (single or multiple) or "Open with". */
fun Intent.sharedAudioUris(): List<Uri> = when (action) {
    Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))
    Intent.ACTION_SEND_MULTIPLE ->
        IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
    Intent.ACTION_VIEW -> listOfNotNull(data)
    else -> emptyList()
}
