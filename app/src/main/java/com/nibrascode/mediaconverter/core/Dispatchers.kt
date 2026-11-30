package com.nibrascode.mediaconverter.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Application-wide scope for work that must outlive a single screen (e.g. writing the recent list). */
object AppScope : CoroutineScope by CoroutineScope(SupervisorJob() + Dispatchers.Default)
