package com.kirin.bilitv

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

class IsolatedPreferencesRule : ExternalResource() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val file = File.createTempFile(
    "isolated-", ".preferences_pb",
    InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
  ).apply { delete() }
  val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

  override fun after() {
    runBlocking { scope.coroutineContext[Job]!!.cancelAndJoin() }
    file.delete()
  }
}
