package com.screentranslator

import android.content.SharedPreferences
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod

class SettingsModule(reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    private val prefs: SharedPreferences =
        reactContext.getSharedPreferences("app_settings", 0)

    override fun getName(): String = "AppSettings"

    @ReactMethod
    fun getString(key: String, promise: Promise) {
        promise.resolve(prefs.getString(key, null))
    }

    @ReactMethod
    fun setString(key: String, value: String, promise: Promise) {
        prefs.edit().putString(key, value).apply()
        promise.resolve(null)
    }

    @ReactMethod
    fun getAll(promise: Promise) {
        val map = Arguments.createMap()
        for ((k, v) in prefs.all) {
            if (v is String) map.putString(k, v)
        }
        promise.resolve(map)
    }

    @ReactMethod
    fun remove(key: String, promise: Promise) {
        prefs.edit().remove(key).apply()
        promise.resolve(null)
    }
}
