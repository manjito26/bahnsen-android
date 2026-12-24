package com.bahnseninstitute.android.data.update

import android.content.Context

fun createAppUpdater(context: Context): AppUpdater = DirectAppUpdater(context.applicationContext)
