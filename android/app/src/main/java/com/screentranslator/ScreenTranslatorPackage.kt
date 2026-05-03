package com.screentranslator

import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.uimanager.ViewManager

class ScreenTranslatorPackage : ReactPackage {

    override fun createNativeModules(reactContext: ReactApplicationContext)
            : List<NativeModule> {
        return listOf(ScreenTranslatorModule(reactContext))
    }

    override fun createViewManagers(reactContext: ReactApplicationContext)
            : List<ViewManager<*, *>> {
        return emptyList()
    }
}
