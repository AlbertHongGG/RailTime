package com.railtime.app

import android.app.Application
import androidx.work.Configuration
import com.railtime.app.core.di.AppGraphOwner
import com.railtime.app.core.di.RailTimeAppGraph
import com.railtime.app.widget.RailTimeWorkerFactory

class RailTimeApplication : Application(), AppGraphOwner, Configuration.Provider {

    override val appGraph: RailTimeAppGraph by lazy {
        RailTimeAppGraph(applicationContext)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(RailTimeWorkerFactory(appGraph))
            .build()
}
