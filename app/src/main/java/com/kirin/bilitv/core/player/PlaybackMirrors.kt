package com.kirin.bilitv.core.player

import java.net.URI
import java.util.concurrent.ConcurrentHashMap

/**
 * UPOS mirrors that serve the same signed `/upgcxcode/` paths as the hosts playurl returns
 * (the host is not part of the signature; BiliPai, BiliUniverse Redirect and UposRedirect rely on this).
 * Overseas mirrors first: playurl often returns only one or two hosts, and from abroad they can stall.
 * `mirrorhwov` is left out: it did not connect from the target TV.
 */
internal val UposMirrorHosts = listOf(
  "upos-hz-mirrorakam.akamaized.net",
  "upos-sz-mirroraliov.bilivideo.com",
  "upos-sz-mirrorcosov.bilivideo.com",
  "upos-sz-mirrorali.bilivideo.com",
  "upos-sz-mirrorcos.bilivideo.com",
  "upos-sz-mirrorhw.bilivideo.com",
)

/** The same signed path on [host]; null for MCDN/PCDN style URLs, whose paths and signatures differ. */
internal fun String.withMirrorHost(host: String): String? {
  val uri = runCatching { URI(this) }.getOrNull() ?: return null
  if (uri.rawPath?.startsWith("/upgcxcode/") != true) return null
  return URI("https", host, uri.rawPath, null).toString() + (uri.rawQuery?.let { "?$it" } ?: "")
}

/**
 * Measured download speed per media host, learned from completed segment loads in this process.
 * Advisory only: it orders the DASH BaseURLs, and Media3's location fallback still handles failures.
 */
class PlaybackHostRanking {
  private val kbpsByHost = ConcurrentHashMap<String, Double>()

  fun recordLoad(host: String?, bytes: Long, durationMs: Long) {
    // Small loads (indexes, audio) measure latency, not throughput.
    if (host.isNullOrBlank() || bytes < MinMeasuredBytes || durationMs <= 0L) return
    val kbps = bytes * 8.0 / durationMs
    kbpsByHost.merge(host, kbps) { old, new -> old * (1 - SmoothingWeight) + new * SmoothingWeight }
  }

  fun recordError(host: String?) {
    if (host.isNullOrBlank()) return
    kbpsByHost[host] = (kbpsByHost[host] ?: 0.0) * ErrorPenalty
  }

  /**
   * The playurl hosts plus mirror rewrites, ordered: hosts measured fast enough for this track by
   * speed, then unmeasured hosts in playurl order, then hosts measured too slow.
   */
  fun arrange(track: PlaybackTrack): PlaybackTrack {
    val original = (listOf(track.baseUrl) + track.backupUrls).filter(String::isNotBlank).distinct()
    val template = original.firstOrNull { it.withMirrorHost(UposMirrorHosts.first()) != null }
    val candidates = (original + UposMirrorHosts.mapNotNull { host -> template?.withMirrorHost(host) })
      .distinctBy(::hostOf)
    if (candidates.isEmpty()) return track
    val neededKbps = track.bandwidth / 1000.0 * SpeedHeadroom
    val (fast, rest) = candidates.partition { url -> (kbpsByHost[hostOf(url)] ?: -1.0) >= neededKbps }
    val (slow, unknown) = rest.partition { url -> kbpsByHost.containsKey(hostOf(url)) }
    val ordered = fast.sortedByDescending { kbpsByHost[hostOf(it)] } + unknown +
      slow.sortedByDescending { kbpsByHost[hostOf(it)] }
    return track.copy(baseUrl = ordered.first(), backupUrls = ordered.drop(1))
  }

  fun snapshot(): Map<String, Double> = HashMap(kbpsByHost)

  /** Earlier measurements fill in hosts this process has not measured yet. */
  fun restore(speeds: Map<String, Double>) {
    speeds.forEach { (host, kbps) -> kbpsByHost.putIfAbsent(host, kbps) }
  }

  private fun hostOf(url: String): String = runCatching { URI(url).host }.getOrNull().orEmpty()

  private companion object {
    const val MinMeasuredBytes = 256L * 1024L
    const val SmoothingWeight = 0.4
    const val ErrorPenalty = 0.3
    // A segment must download at least twice as fast as it plays to keep the buffer growing.
    const val SpeedHeadroom = 2.0
  }
}
