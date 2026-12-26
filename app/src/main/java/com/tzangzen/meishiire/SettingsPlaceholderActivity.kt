package com.tzangzen.meishiire

import android.os.Bundle
import java.lang.ref.WeakReference

class SettingsPlaceholderActivity : DetailPlaceholderActivity() {
    override val hintTextRes: Int
        get() = R.string.settings_placeholder_hint

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentRef = WeakReference(this)
    }

    override fun onDestroy() {
        if (currentRef?.get() === this) {
            currentRef = null
        }
        super.onDestroy()
    }

    companion object {
        private var currentRef: WeakReference<SettingsPlaceholderActivity>? = null

        fun finishIfOpen() {
            currentRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }?.finish()
        }
    }
}
