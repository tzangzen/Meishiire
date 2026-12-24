package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar

class OssLicensesActivity : AppCompatActivity() {

    data class LicenseItem(val name: String, val licenseType: String, val licenseText: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_oss_licenses)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutOssLicenses) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)

        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbarOssLicenses))
        supportActionBar?.apply {
            title = getString(R.string.licenses_title)
            setDisplayHomeAsUpEnabled(true)
        }

        val libraries = buildLicenseList()

        val rv = findViewById<RecyclerView>(R.id.rvLicenses)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = LicenseAdapter(libraries) { item ->
            val message = if (item.licenseText.trim() == item.licenseType.trim()) {
                item.licenseText
            } else {
                "${item.licenseType}\n\n${item.licenseText}"
            }
            val dialog = AlertDialog.Builder(this)
                .setTitle(item.name)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
            dialog.findViewById<TextView>(android.R.id.message)?.let {
                Linkify.addLinks(it, Linkify.WEB_URLS)
                it.movementMethod = LinkMovementMethod.getInstance()
            }
        }
    }

    private fun buildLicenseList(): List<LicenseItem> {
        val apacheFullItem = LicenseItem(
            name = "Apache License 2.0",
            licenseType = "Full text",
            licenseText = readApacheFullText()
        )
        val selfItem = LicenseItem(
            name = "Meishiire",
            licenseType = "GNU General Public License v3.0",
            licenseText = "Meishiire is free software: you can redistribute it and/or modify it " +
                "under the terms of the GNU General Public License as published by the Free " +
                "Software Foundation, version 3. It is distributed in the hope that it will be " +
                "useful, but WITHOUT ANY WARRANTY.\n\n" +
                "Source code: https://github.com/tzangzen/Meishiire\n" +
                "License text: https://www.gnu.org/licenses/gpl-3.0.html"
        )
        val zxingItem = LicenseItem(
            name = "ZXing (com.google.zxing:core 3.5.3)",
            licenseType = "Apache License 2.0",
            licenseText = "Copyright ZXing authors\n\n" +
                "Licensed under the Apache License, Version 2.0. The full license text is in " +
                "the \"Apache License 2.0\" entry on this page.\n\n" +
                "https://github.com/zxing/zxing\n" +
                "https://www.apache.org/licenses/LICENSE-2.0"
        )
        val paddleOcrModelsItem = LicenseItem(
            name = "PaddleOCR models (PP-OCRv6 small det/rec, PP-LCNet_x1_0_doc_ori)",
            licenseType = "Apache License 2.0",
            licenseText = "Copyright PaddlePaddle Authors\n\n" +
                "Converted to MNN format (doc_ori also quantized to int8).\n\n" +
                "Licensed under the Apache License, Version 2.0. The full license text is in " +
                "the \"Apache License 2.0\" entry on this page.\n\n" +
                "https://github.com/PaddlePaddle/PaddleOCR\n" +
                "https://www.apache.org/licenses/LICENSE-2.0"
        )
        val ppocrMnnItem = LicenseItem(
            name = "ppocr-v6-mnn-android (ppocr-mnn 1.0.0)",
            licenseType = "Apache License 2.0",
            licenseText = "Copyright xxddccaa\n\n" +
                "Bundled libMNN.so replaced with a reduced build.\n\n" +
                "Licensed under the Apache License, Version 2.0. The full license text is in " +
                "the \"Apache License 2.0\" entry on this page.\n\n" +
                "https://github.com/xxddccaa/ppocr-v6-mnn-android\n" +
                "https://www.apache.org/licenses/LICENSE-2.0"
        )
        val mnnItem = LicenseItem(
            name = "MNN 3.6.1",
            licenseType = "Apache License 2.0",
            licenseText = "Copyright © 2018 Alibaba Group Holding Limited\n\n" +
                "Built from source with unused components disabled.\n\n" +
                "Licensed under the Apache License, Version 2.0. The full license text is in " +
                "the \"Apache License 2.0\" entry on this page.\n\n" +
                "https://github.com/alibaba/MNN\n" +
                "https://www.apache.org/licenses/LICENSE-2.0"
        )
        val opencvItem = LicenseItem(
            name = "OpenCV 4.12.0",
            licenseType = "Apache License 2.0",
            licenseText = "Copyright (C) 2000-2022 Intel Corporation\n" +
                "Copyright (C) 2009-2011 Willow Garage Inc.\n" +
                "Copyright (C) 2015-2023 OpenCV Foundation\n" +
                "Third party copyrights are property of their respective owners.\n\n" +
                "Built from source with the core and imgproc modules only.\n\n" +
                "Licensed under the Apache License, Version 2.0. The full license text is in " +
                "the \"Apache License 2.0\" entry on this page.\n\n" +
                "https://github.com/opencv/opencv\n" +
                "https://www.apache.org/licenses/LICENSE-2.0"
        )
        val jmnedictItem = LicenseItem(
            name = "JMnedict (EDRDG)",
            licenseType = "CC BY-SA 4.0",
            licenseText = "© Electronic Dictionary Research and Development Group\n\n" +
                "Used for Japanese name kanji frequency statistics; derived data is shared under the same license.\n\n" +
                "License: Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)\n" +
                "https://www.edrdg.org/\n" +
                "https://creativecommons.org/licenses/by-sa/4.0/"
        )
        val unihanItem = LicenseItem(
            name = "Unihan Database",
            licenseType = "Unicode License",
            licenseText = "© Unicode, Inc.\n\n" +
                "Used for kanji reading and glyph variant data.\n\n" +
                "License: Unicode License v3\n" +
                "https://www.unicode.org/charts/unihan.html\n" +
                "https://www.unicode.org/license.txt"
        )
        return listOf(selfItem, zxingItem, paddleOcrModelsItem, ppocrMnnItem, mnnItem, opencvItem, jmnedictItem, unihanItem, apacheFullItem) + loadThirdPartyLicenses()
    }

    private fun readApacheFullText(): String {
        return try {
            resources.openRawResource(R.raw.apache_license_2_0)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }

    private fun loadThirdPartyLicenses(): List<LicenseItem> {
        return try {
            val licenseBytes = resources.openRawResource(R.raw.third_party_licenses).use { it.readBytes() }
            val seenNames = HashSet<String>()
            val items = mutableListOf<LicenseItem>()

            resources.openRawResource(R.raw.third_party_license_metadata)
                .bufferedReader(Charsets.UTF_8)
                .useLines { lines ->
                    for (rawLine in lines) {
                        val line = rawLine.trimEnd('\r')
                        val spaceIdx = line.indexOf(' ')
                        if (spaceIdx <= 0 || spaceIdx >= line.length - 1) continue

                        val rangePart = line.substring(0, spaceIdx)
                        val name = line.substring(spaceIdx + 1).trim()
                        if (name.isEmpty()) continue

                        val colonIdx = rangePart.indexOf(':')
                        if (colonIdx <= 0 || colonIdx >= rangePart.length - 1) continue

                        val start = rangePart.substring(0, colonIdx).toIntOrNull() ?: continue
                        val length = rangePart.substring(colonIdx + 1).toIntOrNull() ?: continue
                        if (start < 0 || length < 0 || start.toLong() + length.toLong() > licenseBytes.size) continue

                        if (!seenNames.add(name)) continue

                        val licenseText = String(licenseBytes, start, length, Charsets.UTF_8)
                        items.add(LicenseItem(name, resolveLicenseType(licenseText), licenseText))
                    }
                }

            items.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            items
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun resolveLicenseType(licenseText: String): String {
        if (licenseText.contains("apache.org/licenses/LICENSE-2.0")) {
            return "Apache License 2.0"
        }
        val firstLine = licenseText
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: ""
        return if (firstLine.length > 60) {
            firstLine.take(60) + "…"
        } else {
            firstLine
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private class LicenseAdapter(
        private val items: List<LicenseItem>,
        private val onItemClick: (LicenseItem) -> Unit
    ) : RecyclerView.Adapter<LicenseAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvName: TextView = view.findViewById(R.id.tvLibName)
            val tvLicense: TextView = view.findViewById(R.id.tvLibLicense)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_oss_license, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvName.text = item.name
            holder.tvLicense.text = item.licenseType
            holder.itemView.setOnClickListener { onItemClick(item) }
        }

        override fun getItemCount() = items.size
    }
}
