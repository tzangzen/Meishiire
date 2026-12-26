package com.tzangzen.meishiire

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.tzangzen.meishiire.util.EdgeToEdgeHelper

open class DetailPlaceholderActivity : AppCompatActivity() {

    protected open val hintTextRes: Int
        get() = R.string.detail_placeholder_hint

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_placeholder)

        val rootLayout = findViewById<View>(R.id.rootLayoutDetailPlaceholder)
        EdgeToEdgeHelper.applyEdgeToEdge(
            this,
            rootLayout,
            applyTopPadding = true,
            applyBottomPadding = true
        )
        findViewById<TextView>(R.id.tvPlaceholderHint).setText(hintTextRes)
    }
}
