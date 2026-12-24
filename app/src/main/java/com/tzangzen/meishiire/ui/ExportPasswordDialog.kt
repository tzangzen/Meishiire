package com.tzangzen.meishiire.ui

import android.content.Context
import android.content.DialogInterface
import android.view.LayoutInflater
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.tzangzen.meishiire.R
import java.util.Arrays

sealed class PasswordResult {
    object NoEncryption : PasswordResult()
    class Encrypted(val password: CharArray) : PasswordResult()
    object Cancelled : PasswordResult()
}

class ExportPasswordDialog(
    private val context: Context,
    private val isCsvMode: Boolean,
    private val onResult: (PasswordResult) -> Unit
) {
    private var dialog: AlertDialog? = null
    private var etPwd: TextInputEditText? = null
    private var etConfirm: TextInputEditText? = null
    private var delivered = false

    fun show(): AlertDialog {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_export_password, null)
        val tvDesc = view.findViewById<TextView>(R.id.tvExportPwdDesc)
        val tilConfirm = view.findViewById<TextInputLayout>(R.id.tilExportPwdConfirm)
        etPwd = view.findViewById(R.id.etExportPwd)
        etConfirm = view.findViewById(R.id.etExportPwdConfirm)

        tvDesc.setText(
            if (isCsvMode) R.string.dialog_export_pwd_desc_csv
            else R.string.dialog_export_pwd_desc_backup
        )

        val builtDialog = AlertDialog.Builder(context)
            .setTitle(R.string.dialog_export_pwd_title)
            .setView(view)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                // dismissListener will deliver Cancelled if not yet delivered
            }
            .create()

        builtDialog.setOnShowListener {
            val okButton = builtDialog.getButton(DialogInterface.BUTTON_POSITIVE)
            okButton.setOnClickListener {
                tilConfirm.error = null

                val pText = etPwd?.text
                val pLen = pText?.length ?: 0
                val pwd = if (pLen > 0) {
                    CharArray(pLen).also { pText?.getChars(0, pLen, it, 0) }
                } else {
                    CharArray(0)
                }

                val cText = etConfirm?.text
                val cLen = cText?.length ?: 0
                val confirm = if (cLen > 0) {
                    CharArray(cLen).also { cText?.getChars(0, cLen, it, 0) }
                } else {
                    CharArray(0)
                }

                val isMatch = pwd.contentEquals(confirm)
                Arrays.fill(confirm, '\u0000')

                if (pwd.isEmpty()) {
                    if (!isMatch) {
                        // Password field is empty while confirmation field is not
                        tilConfirm.error = context.getString(R.string.dialog_export_pwd_mismatch)
                        Arrays.fill(pwd, '\u0000')
                        return@setOnClickListener
                    }
                    delivered = true
                    builtDialog.dismiss()
                    onResult(PasswordResult.NoEncryption)
                    return@setOnClickListener
                }

                if (!isMatch) {
                    tilConfirm.error = context.getString(R.string.dialog_export_pwd_mismatch)
                    Arrays.fill(pwd, '\u0000')
                    return@setOnClickListener
                }

                delivered = true
                builtDialog.dismiss()
                onResult(PasswordResult.Encrypted(pwd))
            }
        }

        builtDialog.setOnDismissListener {
            etPwd?.text?.clear()
            etConfirm?.text?.clear()
            if (!delivered) {
                delivered = true
                onResult(PasswordResult.Cancelled)
            }
        }

        dialog = builtDialog
        builtDialog.show()
        return builtDialog
    }

    fun dismissAndClear() {
        etPwd?.text?.clear()
        etConfirm?.text?.clear()
        dialog?.dismiss()
    }
}
