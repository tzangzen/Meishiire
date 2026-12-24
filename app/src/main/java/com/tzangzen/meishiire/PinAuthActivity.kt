package com.tzangzen.meishiire

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.tzangzen.meishiire.util.EdgeToEdgeHelper

class PinAuthActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val MODE_UNLOCK = 1
        const val MODE_SETUP = 2
        const val MODE_VERIFY_OLD = 3

        const val RESULT_VERIFIED = 101
    }

    private lateinit var pinManager: AppPinManager
    private lateinit var hiddenInput: EditText
    private lateinit var textTitle: TextView
    private lateinit var textSubtitle: TextView
    private lateinit var textError: TextView
    private lateinit var btnForgot: TextView
    private lateinit var dots: List<View>

    private var mode = MODE_UNLOCK
    private var setupFirstPin: String? = null
    private var isConfirmStep = false
    private var countdownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pin_auth)
        EdgeToEdgeHelper.applyEdgeToEdgeWithIme(this, findViewById(R.id.pin_root_layout))

        pinManager = AppPinManager.getInstance(this)
        mode = intent.getIntExtra(EXTRA_MODE, MODE_UNLOCK)

        initViews()
        setupListeners()
        updateUiForCurrentState()
    }

    private fun initViews() {
        hiddenInput = findViewById(R.id.edit_pin_hidden)
        textTitle = findViewById(R.id.text_pin_title)
        textSubtitle = findViewById(R.id.text_pin_subtitle)
        textError = findViewById(R.id.text_pin_error)
        btnForgot = findViewById(R.id.btn_forgot_pin)

        dots = listOf(
            findViewById(R.id.dot_1),
            findViewById(R.id.dot_2),
            findViewById(R.id.dot_3),
            findViewById(R.id.dot_4)
        )
    }

    private fun setupListeners() {
        findViewById<View>(R.id.pin_root_layout).setOnClickListener {
            showKeyboard()
        }

        btnForgot.setOnClickListener {
            showForgotPinExplanationDialog()
        }

        hiddenInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateDots(s?.length ?: 0)
                if ((s?.length ?: 0) == 4) {
                    val inputPin = s.toString()
                    Handler(Looper.getMainLooper()).postDelayed({
                        handlePinEntered(inputPin)
                    }, 100)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun updateDots(count: Int) {
        dots.forEachIndexed { index, view ->
            view.isSelected = index < count
        }
    }

    private fun updateUiForCurrentState() {
        val remainingLockout = pinManager.getRemainingLockoutSeconds()
        if (remainingLockout > 0) {
            startLockoutCountdown(remainingLockout)
            return
        }

        when (mode) {
            MODE_UNLOCK -> {
                textTitle.setText(R.string.pin_auth_title)
                textSubtitle.setText(R.string.pin_auth_subtitle)
                btnForgot.visibility = View.VISIBLE
            }
            MODE_SETUP -> {
                btnForgot.visibility = View.GONE
                if (!isConfirmStep) {
                    textTitle.setText(R.string.pin_setup_enter_new)
                    textSubtitle.setText(R.string.pref_app_pin_summary)
                } else {
                    textTitle.setText(R.string.pin_setup_enter_confirm)
                    textSubtitle.setText(R.string.pin_setup_enter_confirm)
                }
            }
            MODE_VERIFY_OLD -> {
                textTitle.setText(R.string.pin_verify_current_title)
                textSubtitle.setText(R.string.pin_verify_current_desc)
                btnForgot.visibility = View.GONE
            }
        }
        textError.text = ""
        hiddenInput.isEnabled = true
        showKeyboard()
    }

    private fun handlePinEntered(pin: String) {
        hiddenInput.text.clear()
        when (mode) {
            MODE_UNLOCK -> {
                when (val result = pinManager.verifyPin(pin)) {
                    is AppPinManager.VerifyResult.Success -> {
                        BiometricLockManager.isSessionUnlocked = true
                        BiometricLockManager.lastBackgroundTimestamp = 0L
                        setResult(Activity.RESULT_OK)
                        finish()
                    }
                    is AppPinManager.VerifyResult.Incorrect -> {
                        textError.text = getString(R.string.pin_incorrect_attempts_left, result.remainingAttempts)
                    }
                    is AppPinManager.VerifyResult.LockedOut -> {
                        startLockoutCountdown(result.lockoutSeconds)
                    }
                }
            }
            MODE_SETUP -> {
                if (!isConfirmStep) {
                    setupFirstPin = pin
                    isConfirmStep = true
                    updateUiForCurrentState()
                } else {
                    if (setupFirstPin == pin) {
                        pinManager.setupPin(pin)
                        setResult(Activity.RESULT_OK)
                        finish()
                    } else {
                        isConfirmStep = false
                        setupFirstPin = null
                        textError.text = getString(R.string.pin_setup_mismatch)
                        updateUiForCurrentState()
                    }
                }
            }
            MODE_VERIFY_OLD -> {
                when (val result = pinManager.verifyPin(pin)) {
                    is AppPinManager.VerifyResult.Success -> {
                        setResult(RESULT_VERIFIED)
                        finish()
                    }
                    is AppPinManager.VerifyResult.Incorrect -> {
                        textError.text = getString(R.string.pin_incorrect_attempts_left, result.remainingAttempts)
                    }
                    is AppPinManager.VerifyResult.LockedOut -> {
                        startLockoutCountdown(result.lockoutSeconds)
                    }
                }
            }
        }
    }

    private fun startLockoutCountdown(seconds: Long) {
        countdownTimer?.cancel()
        hiddenInput.isEnabled = false
        hideKeyboard()

        countdownTimer = object : CountDownTimer(seconds * 1000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val sec = (millisUntilFinished + 999) / 1000
                textError.text = getString(R.string.pin_locked_out_countdown, sec)
            }
            override fun onFinish() {
                updateUiForCurrentState()
            }
        }.start()
    }

    private fun showKeyboard() {
        hiddenInput.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(hiddenInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(hiddenInput.windowToken, 0)
    }

    private fun showForgotPinExplanationDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.pin_forgot_dialog_title)
            .setMessage(R.string.pin_forgot_dialog_desc)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.pin_forgot_action_clear) { _, _ ->
                showClearDataConfirmationDialog()
            }
            .show()
    }

    private fun showClearDataConfirmationDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.pin_clear_keyword)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.pin_clear_confirm_title)
            .setMessage(R.string.pin_clear_confirm_desc)
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.pin_forgot_action_clear) { _, _ ->
                val keyword = input.text.toString().trim()
                if (keyword == getString(R.string.pin_clear_keyword)) {
                    (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.clearApplicationUserData()
                } else {
                    Toast.makeText(this, R.string.pin_clear_keyword_error, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    override fun onBackPressed() {
        if (mode == MODE_UNLOCK) {
            moveTaskToBack(true)
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countdownTimer?.cancel()
    }
}
