package com.kirin.bilitv.core.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.kirin.bilitv.MainActivity

internal data class HomeChannelLink(
  val kind: HomeChannelKind,
  val bvid: String? = null,
) {
  fun toUri(): Uri {
    return Uri.Builder()
      .scheme(Scheme)
      .authority(Host)
      .appendPath(kind.key)
      .apply { bvid?.let { appendQueryParameter(BvidParameter, it) } }
      .build()
  }

  fun toIntent(context: Context): Intent {
    return Intent(context, MainActivity::class.java).apply {
      data = toUri()
      addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
  }
}

internal fun parseHomeChannelLink(uri: Uri?): HomeChannelLink? {
  if (uri == null || uri.scheme != Scheme || uri.host != Host || uri.port != -1 ||
    uri.userInfo != null || uri.fragment != null || uri.pathSegments.size != 1
  ) {
    return null
  }

  val kind = HomeChannelKind.entries.firstOrNull { kind -> kind.key == uri.pathSegments.single() }
    ?: return null
  if (uri.encodedPath != "/${kind.key}") {
    return null
  }
  val parameterNames = uri.queryParameterNames
  if (parameterNames.isEmpty()) {
    return HomeChannelLink(kind).takeIf { uri.encodedQuery == null }
  }
  if (parameterNames != setOf(BvidParameter)) {
    return null
  }
  val bvids = uri.getQueryParameters(BvidParameter)
  val bvid = bvids.singleOrNull()?.takeIf(::isValidBvid) ?: return null
  if (uri.encodedQuery != "$BvidParameter=$bvid") {
    return null
  }
  return HomeChannelLink(kind, bvid)
}

internal fun Intent.parseHomeChannelLink(): HomeChannelLink? {
  return parseHomeChannelLink(data)
}

private fun isValidBvid(value: String): Boolean {
  return value.length == BvidLength && value.startsWith(BvidPrefix) &&
    value.drop(BvidPrefix.length).all { character ->
      character in '0'..'9' || character in 'A'..'Z' || character in 'a'..'z'
    }
}

private const val Scheme = "bilitv"
private const val Host = "home"
private const val BvidParameter = "bvid"
private const val BvidPrefix = "BV"
private const val BvidLength = 12
