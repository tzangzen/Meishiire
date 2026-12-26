package com.tzangzen.meishiire

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.tzangzen.meishiire.util.EdgeToEdgeHelper

class SettingsChoiceActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra(EXTRA_KEY)?.takeIf { it.isNotEmpty() }
        val options = intent.getStringArrayExtra(EXTRA_OPTIONS)?.takeIf { it.isNotEmpty() }
        if (key == null || options == null) {
            finish()
            return
        }
        val titleRes = intent.getIntExtra(EXTRA_TITLE_RES, 0)
        val selected = intent.getIntExtra(EXTRA_SELECTED_INDEX, -1)

        setContentView(R.layout.activity_settings_choice)
        EdgeToEdgeHelper.applyEdgeToEdge(
            this,
            findViewById(R.id.rootLayoutSettingsChoice),
            applyTopPadding = true,
            applyBottomPadding = true
        )

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbarSettingsChoice)
        if (titleRes != 0) toolbar.setTitle(titleRes)
        toolbar.setNavigationOnClickListener { finish() }

        val lv = findViewById<ListView>(R.id.lvSettingsChoice)
        lv.adapter = ArrayAdapter(this, R.layout.item_settings_choice, options)
        if (selected in options.indices) lv.setItemChecked(selected, true)
        lv.setOnItemClickListener { _, _, position, _ ->
            setResult(RESULT_OK, Intent().putExtra(EXTRA_KEY, key).putExtra(EXTRA_SELECTED_INDEX, position))
            finish()
        }
    }

    companion object {
        const val EXTRA_KEY = "extra_key"
        const val EXTRA_TITLE_RES = "extra_title_res"
        const val EXTRA_OPTIONS = "extra_options"
        const val EXTRA_SELECTED_INDEX = "extra_selected_index"
    }
}
