package com.screentranslator

import android.content.Intent
import com.facebook.react.ReactActivity
import com.facebook.react.ReactActivityDelegate
import com.facebook.react.defaults.DefaultNewArchitectureEntryPoint.fabricEnabled
import com.facebook.react.defaults.DefaultReactActivityDelegate

class MainActivity : ReactActivity() {

  override fun getMainComponentName(): String = "ScreenTranslator"

  override fun createReactActivityDelegate(): ReactActivityDelegate =
      DefaultReactActivityDelegate(this, mainComponentName, fabricEnabled)

  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    super.onActivityResult(requestCode, resultCode, data)

    if (requestCode == ScreenTranslatorModule.REQUEST_CODE) {
      ScreenTranslatorModule.instance?.handlePermissionResult(resultCode, data)
    }
  }

  override fun onResume() {
    super.onResume()
    // Sync capture state with React Native when app comes to foreground
    ScreenTranslatorModule.instance?.syncCaptureState()
  }

  override fun onDestroy() {
    // Stop capture service when app is swiped away from recents
    ScreenCaptureNotificationService.stop(this)
    super.onDestroy()
  }
}
