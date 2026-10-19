package com.kirin.bilitv.core.model

data class SearchResults(
  val videos: List<VideoSummary> = emptyList(),
  val bangumi: List<SearchSeason> = emptyList(),
  val movies: List<SearchSeason> = emptyList(),
  val users: List<SearchUser> = emptyList(),
  val liveRooms: List<LiveRoomSummary> = emptyList(),
) {
  val isEmpty: Boolean get() = videos.isEmpty() && bangumi.isEmpty() && movies.isEmpty() && users.isEmpty() && liveRooms.isEmpty()
}

data class SearchSeason(val seasonId: Long, val title: String, val cover: String, val subtitle: String)
data class SearchUser(val mid: Long, val name: String, val face: String, val signature: String)
