package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.LiveRoomSummary
import com.kirin.bilitv.core.model.LivePlaybackInfo
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.WatchLaterItem
import com.kirin.bilitv.core.model.FavoriteFolder
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first

class VideoRepository(
  private val apiClient: BiliApiClient,
  private val wbiKeyRepository: WbiKeyRepository,
  private val wbiSigner: WbiSigner,
  private val sessionStore: SessionStore,
) {
  private val actionsRepository = VideoActionsRepository(apiClient, sessionStore)

  private val spaceVideoRepository = SpaceVideoRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
  )
  private val searchVideoRepository = SearchVideoRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
  )
  private val homeVideoRepository = HomeVideoRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
  )
  private val liveRepository = LiveRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )
  private val watchLaterRepository = WatchLaterRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )
  private val favoriteRepository = FavoriteRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )
  private val userFeedRepository = UserFeedRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )

  suspend fun getHomeSectionVideos(
    section: HomeSection,
    page: Int = 1,
    idx: Int = 0,
  ): List<VideoSummary> {
    return homeVideoRepository.getHomeSectionVideos(
      section = section,
      page = page,
      idx = idx,
    )
  }

  suspend fun getRecommendVideos(idx: Int = 0): List<VideoSummary> {
    return homeVideoRepository.getRecommendVideos(idx)
  }

  suspend fun getRelatedVideos(bvid: String): List<VideoSummary> {
    return homeVideoRepository.getRelatedVideos(bvid)
  }

  suspend fun getRankingVideos(category: com.kirin.bilitv.core.model.RankingCategory = com.kirin.bilitv.core.model.RankingCategory.All): List<VideoSummary> {
    return homeVideoRepository.getRankingVideos(category)
  }
  suspend fun getVideoActionState(aid: Long) = actionsRepository.getState(aid)
  suspend fun setVideoLike(aid: Long, liked: Boolean) = actionsRepository.setLike(aid, liked)
  suspend fun addVideoCoins(aid: Long, count: Int) = actionsRepository.addCoins(aid, count)
  suspend fun setVideoFavorite(aid: Long, folderId: Long, added: Boolean) =
    actionsRepository.setFavorite(aid, folderId, added)

  suspend fun getFavoriteFolders(aid: Long? = null): List<FavoriteFolder> {
    return favoriteRepository.getFolders(aid)
  }

  suspend fun getFavoriteSubscriptions() = favoriteRepository.getSubscriptions()

  suspend fun getFavoriteVideos(folder: FavoriteFolder, page: Int = 1): List<VideoSummary> {
    return favoriteRepository.getVideos(folder.mediaId, page, folder.subscription)
  }


  suspend fun getRecommendedLiveRooms(page: Int = 1): List<LiveRoomSummary> {
    return liveRepository.getRecommendedRooms(page)
  }
  suspend fun getLivePlaybackInfo(roomId: Long, title: String): LivePlaybackInfo {
    return liveRepository.getPlaybackInfo(roomId = roomId, title = title)
  }
  suspend fun getWatchLaterItems(): List<WatchLaterItem> {
    return watchLaterRepository.getItems()
  }

  suspend fun addToWatchLater(bvid: String): Boolean {
    return watchLaterRepository.add(bvid)
  }

  suspend fun deleteWatchLater(aid: Long): Boolean {
    return watchLaterRepository.delete(aid)
  }

  suspend fun getSpaceVideos(
    mid: Long,
    page: Int = 1,
    order: String = SpaceOrderPubdate,
    retryMode: SpaceVideoRetryMode = SpaceVideoRetryMode.Interactive,
  ): List<VideoSummary> {
    return spaceVideoRepository.getSpaceVideos(
      mid = mid,
      page = page,
      order = order,
      retryMode = retryMode,
    )
  }

  suspend fun getSpaceProfile(mid: Long) = spaceVideoRepository.getProfile(mid)

  suspend fun getRelationAttribute(mid: Long): Int {
    require(mid > 0)
    val session = sessionStore.session.first()
    if (!session.isLoggedIn) return 0
    val root = apiClient.getJson(BiliApiEndpoints.Relation,
      params = mapOf("fid" to mid.toString()), sessData = session.sessData).rootObject()
    root.requireBiliCodeOk("relation")
    return root.obj("data")?.int("attribute") ?: 0
  }

  suspend fun setBlocked(mid: Long, blocked: Boolean) {
    require(mid > 0)
    val session = sessionStore.session.first()
    check(!session.sessData.isNullOrBlank() && !session.biliJct.isNullOrBlank())
    val root = apiClient.postFormJson(BiliApiEndpoints.RelationModify,
      params = mapOf("fid" to mid.toString(), "act" to if (blocked) "5" else "6", "csrf" to session.biliJct),
      sessData = session.sessData, biliJct = session.biliJct).rootObject()
    root.requireBiliCodeOk("relation modify")
  }

  suspend fun checkFollowStatus(mid: Long): Boolean {
    if (mid <= 0L) return false

    val sessData = sessionStore.sessData.first()
    if (sessData.isNullOrBlank()) return false

    val root = apiClient.getJson(
      url = BiliApiEndpoints.Relation,
      params = mapOf("fid" to mid.toString()),
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("relation")

    val attribute = root.obj("data")?.int("attribute") ?: 0
    return attribute == FollowAttribute || attribute == MutualFollowAttribute
  }

  suspend fun setFollowStatus(mid: Long, follow: Boolean): Boolean {
    if (mid <= 0L) return false

    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    if (sessData.isNullOrBlank() || biliJct.isNullOrBlank()) return false

    val root = apiClient.postFormJson(
      url = BiliApiEndpoints.RelationModify,
      params = mapOf(
        "fid" to mid.toString(),
        "act" to if (follow) FollowAction.toString() else UnfollowAction.toString(),
        "csrf" to biliJct,
      ),
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("relation modify")
    return true
  }

  suspend fun searchVideos(
    keyword: String,
    page: Int = 1,
    order: String = SearchOrderTotalRank,
  ): List<VideoSummary> {
    return searchVideoRepository.searchVideos(
      keyword = keyword,
      page = page,
      order = order,
    )
  }


  suspend fun searchAll(keyword: String) = searchVideoRepository.searchAll(keyword)

  suspend fun getSearchSuggestions(keyword: String): List<String> {
    return searchVideoRepository.getSearchSuggestions(keyword)
  }

  suspend fun getFollowingUsers(page: Int = 1) = userFeedRepository.getFollowingUsers(page)
  suspend fun getFollowedSeasons(type: Int, page: Int = 1) = userFeedRepository.getFollowedSeasons(type, page)
  suspend fun getWeeklyVideos() = homeVideoRepository.getWeeklyVideos()

  suspend fun getDynamicFeed(offset: String = ""): DynamicFeedPage {
    return userFeedRepository.getDynamicFeed(offset)
  }

  suspend fun getHistoryPage(
    pageSize: Int = HistoryPageSize,
    viewAt: Long = 0L,
    max: Long = 0L,
  ): HistoryFeedPage {
    return userFeedRepository.getHistoryPage(
      pageSize = pageSize,
      viewAt = viewAt,
      max = max,
    )
  }

  private companion object {
    const val SearchOrderTotalRank = "totalrank"
    const val HistoryPageSize = 30
    const val SpaceOrderPubdate = "pubdate"
    const val FollowAction = 1
    const val UnfollowAction = 2
    const val FollowAttribute = 2
    const val MutualFollowAttribute = 6
  }
}
