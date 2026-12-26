package com.tzangzen.meishiire

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.window.embedding.ActivityEmbeddingController
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

class DialogHostActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val cont = pending
        if (savedInstanceState != null || cont == null || !cont.isActive) {
            pending = null
            finishWithoutAnimation()
            return
        }

        val alive = currentRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
        if (alive != null && alive !== this) {
            pending = null
            cont.resume(alive)
            finishWithoutAnimation()
            return
        }

        // Touches only reach this view when no dialog window is showing; close to avoid a stuck overlay.
        val root = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnClickListener { finishWithoutAnimation() }
        }
        setContentView(root)

        currentRef = WeakReference(this)
        pending = null
        cont.resume(this)
    }

    override fun onDestroy() {
        if (currentRef?.get() === this) {
            currentRef = null
        }
        super.onDestroy()
    }

    private fun finishWithoutAnimation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            finish()
        } else {
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        private var currentRef: WeakReference<DialogHostActivity>? = null
        private var pending: CancellableContinuation<Activity>? = null

        suspend fun acquire(caller: Activity): Activity {
            BiometricLockManager.awaitUnlock(caller)
            if (!ActivityEmbeddingController.getInstance(caller).isActivityEmbedded(caller)) {
                return caller
            }
            currentRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }?.let { return it }

            return suspendCancellableCoroutine { cont ->
                val hadPending = pending != null
                pending?.cancel()
                pending = cont
                cont.invokeOnCancellation {
                    if (pending === cont) {
                        pending = null
                    }
                }
                if (!hadPending) {
                    val intent = Intent(caller, DialogHostActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    try {
                        caller.startActivity(intent)
                    } catch (e: Throwable) {
                        if (pending === cont) {
                            pending = null
                        }
                        throw e
                    }
                }
            }
        }

        fun release(host: Activity?) {
            if (host is DialogHostActivity && !host.isFinishing && !host.isDestroyed) {
                host.finishWithoutAnimation()
            }
        }
    }
}
