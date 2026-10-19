package com.kirin.bilitv.core.model

import com.kirin.bilitv.R

enum class RankingCategory(val titleRes: Int, val id: Int, val season: Boolean = false) {
  All(R.string.rank_all, 0), Animation(R.string.rank_animation, 1005),
  Bangumi(R.string.rank_bangumi, 1, true), Chinese(R.string.rank_chinese, 4, true),
  Music(R.string.rank_music, 1003), Dance(R.string.rank_dance, 1004),
  Games(R.string.rank_games, 1008), Knowledge(R.string.rank_knowledge, 1010),
  Technology(R.string.rank_technology, 1012), Sports(R.string.rank_sports, 1018),
  Cars(R.string.rank_cars, 1013), Life(R.string.rank_life, 160),
  Food(R.string.rank_food, 1020), Animals(R.string.rank_animals, 1024),
  Remix(R.string.rank_remix, 1007), Fashion(R.string.rank_fashion, 1014),
  Entertainment(R.string.rank_entertainment, 1002), Film(R.string.rank_film, 1001),
}
