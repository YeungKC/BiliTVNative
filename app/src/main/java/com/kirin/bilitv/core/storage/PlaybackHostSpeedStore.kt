package com.kirin.bilitv.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

/** Measured media-host speeds (host to kbps), kept so mirror ranking survives app restarts. */
class PlaybackHostSpeedStore(private val dataStore: DataStore<Preferences>) {
  constructor(context: Context) : this(context.biliDataStore)

  suspend fun load(): Map<String, Double> =
    dataStore.data.first()[Key].orEmpty().lineSequence().mapNotNull { line ->
      val host = line.substringBefore('=', "")
      val kbps = line.substringAfter('=', "").toDoubleOrNull()
      if (host.isBlank() || kbps == null) null else host to kbps
    }.toMap()

  suspend fun save(speeds: Map<String, Double>) {
    dataStore.edit { it[Key] = speeds.entries.joinToString("\n") { (host, kbps) -> "$host=${kbps.toLong()}" } }
  }

  private companion object {
    val Key = stringPreferencesKey("playback_host_kbps")
  }
}
