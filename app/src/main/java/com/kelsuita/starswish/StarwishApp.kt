package com.kelsuita.starswish

import android.app.Application
import android.os.Build
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.LocalDataClock
import com.kelsuita.starswish.data.SavingsStore

/** Loads the packaged language files before any Activity, service or store can look up copy. */
class StarwishApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Languages.attach(this)
        LocalDataClock.attach(this)
        if (Build.VERSION.SDK_INT >= 34) {
            PredictiveBack.apply(applicationInfo, SavingsStore(this).predictiveBackEnabled())
        }
    }
}
