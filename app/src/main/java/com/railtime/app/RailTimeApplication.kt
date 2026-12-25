package com.railtime.app

import android.app.Application
import com.railtime.app.core.di.AppGraphOwner
import com.railtime.app.core.di.RailTimeAppGraph

class RailTimeApplication : Application(), AppGraphOwner {
    override val appGraph: RailTimeAppGraph by lazy {
        RailTimeAppGraph(applicationContext)
    }
}
