package com.tzangzen.meishiire

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.window.embedding.RuleController
import com.tzangzen.meishiire.recognition.JpZipDict

class MeishiireApp : Application(), Application.ActivityLifecycleCallbacks {

    private var activityReferences = 0
    private var isActivityChangingConfigurations = false
    private val settingsSubPages = mutableSetOf<Activity>()

    fun finishSettingsSubPages() {
        settingsSubPages.toList().forEach { it.finish() }
    }

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppPreferences.getThemeMode(this))
        JpZipDict.opener = { name -> try { assets.open(name) } catch (e: Exception) { null } }
        RuleController.getInstance(this).setRules(RuleController.parseRules(this, R.xml.split_config))
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) {
        if (++activityReferences == 1 && !isActivityChangingConfigurations) {
            if (activity !is BiometricAuthActivity && activity !is SplashActivity && BiometricLockManager.shouldAuthenticate(this)) {
                BiometricLockManager.isSessionUnlocked = false
                launchBiometricAuth(activity)
            }
        }
    }

    private fun launchBiometricAuth(activity: Activity) {
        val intent = Intent(activity, BiometricAuthActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        activity.startActivity(intent)
    }

    override fun onActivityStopped(activity: Activity) {
        isActivityChangingConfigurations = activity.isChangingConfigurations
        if (--activityReferences == 0 && !isActivityChangingConfigurations) {
            BiometricLockManager.lastBackgroundTimestamp = System.currentTimeMillis()
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (activity is ExternalAiListActivity ||
            activity is GeminiApiSettingsActivity ||
            activity is ProviderSettingsActivity ||
            activity is OssLicensesActivity ||
            activity is SettingsChoiceActivity
        ) {
            settingsSubPages.add(activity)
        }
    }
    override fun onActivityResumed(activity: Activity) {
        if (activity !is BiometricAuthActivity &&
            activity !is SplashActivity &&
            activity !is PinAuthActivity &&
            BiometricLockManager.isBiometricLockEnabled(activity) &&
            !BiometricLockManager.isSessionUnlocked
        ) {
            launchBiometricAuth(activity)
        }
    }
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {
        settingsSubPages.remove(activity)
    }
}
