package com.tzangzen.meishiire.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import com.tzangzen.meishiire.R

object FullscreenImageViewer {
    fun show(
        activity: Activity,
        bitmap: Bitmap,
        onLongPress: ((ZoomableImageView) -> Unit)? = null
    ) {
        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_full_image_viewer)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val ivFull = dialog.findViewById<ZoomableImageView>(R.id.ivFullCardImage)
        val viewerRoot = dialog.findViewById<View>(R.id.viewerRoot)
        ivFull.setImageBitmap(bitmap)

        viewerRoot.setOnClickListener { dialog.dismiss() }
        ivFull.onSingleTapConfirmedListener = { dialog.dismiss() }
        ivFull.onLongClickListenerCustom = {
            onLongPress?.invoke(ivFull)
        }

        dialog.show()
    }
}
