package com.tzangzen.meishiire.ui

import android.content.Context
import android.content.DialogInterface
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.tzangzen.meishiire.R
import com.tzangzen.meishiire.util.PasswordValidationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Arrays

sealed class ImportPasswordResult {
    class Confirmed(val password: CharArray) : ImportPasswordResult()
    object Cancelled : ImportPasswordResult()
}

class ImportPasswordDialog(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val onValidate: suspend (CharArray) -> PasswordValidationResult,
    private val onResult: (ImportPasswordResult) -> Unit
) {
    private var dialog: AlertDialog? = null
    private var etPwd: TextInputEditText? = null
    private var tilPwd: TextInputLayout? = null
    private var validateJob: Job? = null
    private var delivered = false
    private var dismissed = false

    fun show(): AlertDialog {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_import_password, null)
        tilPwd = view.findViewById(R.id.tilImportPwd)
        etPwd = view.findViewById(R.id.etImportPwd)

        val builtDialog = AlertDialog.Builder(context)
            .setTitle(R.string.dialog_import_pwd_title)
            .setView(view)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel) { _, _ -> }
            .create()

        builtDialog.setOnShowListener {
            val okButton = builtDialog.getButton(DialogInterface.BUTTON_POSITIVE)
            okButton.setOnClickListener {
                tilPwd?.error = null
                val pText = etPwd?.text
                val pLen = pText?.length ?: 0
                if (pLen == 0) {
                    tilPwd?.error = context.getString(R.string.dialog_import_pwd_incorrect)
                    return@setOnClickListener
                }

                val pwd = CharArray(pLen).also { pText?.getChars(0, pLen, it, 0) }

                okButton.isEnabled = false
                etPwd?.isEnabled = false

                validateJob?.cancel()
                val job = coroutineScope.launch {
                    try {
                        val valResult = withContext(Dispatchers.IO) {
                            onValidate(pwd)
                        }

                        if (!isActive || dismissed) {
                            return@launch
                        }

                        when (valResult) {
                            is PasswordValidationResult.Valid -> {
                                delivered = true
                                val copy = pwd.copyOf()
                                dismissed = true
                                etPwd?.text?.clear()
                                dialog?.dismiss()
                                onResult(ImportPasswordResult.Confirmed(copy))
                            }
                            is PasswordValidationResult.WrongPassword -> {
                                tilPwd?.error = context.getString(R.string.dialog_import_pwd_incorrect)
                                okButton.isEnabled = true
                                etPwd?.isEnabled = true
                            }
                            is PasswordValidationResult.InvalidFormat,
                            is PasswordValidationResult.NotEncrypted -> {
                                tilPwd?.error = context.getString(R.string.dialog_import_pwd_invalid)
                                okButton.isEnabled = true
                                etPwd?.isEnabled = true
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        if (isActive && !dismissed) {
                            tilPwd?.error = context.getString(R.string.dialog_import_pwd_invalid)
                            okButton.isEnabled = true
                            etPwd?.isEnabled = true
                        }
                    } finally {
                        Arrays.fill(pwd, '\u0000')
                    }
                }
                job.invokeOnCompletion {
                    Arrays.fill(pwd, '\u0000')
                }
                validateJob = job
            }
        }

        builtDialog.setOnDismissListener {
            dismissed = true
            validateJob?.cancel()
            etPwd?.text?.clear()
            if (!delivered) {
                delivered = true
                onResult(ImportPasswordResult.Cancelled)
            }
        }

        dialog = builtDialog
        builtDialog.show()
        return builtDialog
    }

    fun dismissAndClear() {
        dismissed = true
        validateJob?.cancel()
        etPwd?.text?.clear()
        dialog?.dismiss()
    }
}
