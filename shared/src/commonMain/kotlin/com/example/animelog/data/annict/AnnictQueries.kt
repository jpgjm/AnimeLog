package com.example.animelog.data.annict

/**
 * GraphQL documents sent to https://api.annict.com/graphql. Field names follow Annict's schema
 * (rails/app/graphql/beta/schema.graphql); validated against it by tools/validate_graphql.mjs.
 */
object AnnictQueries {
    private const val WORK_SUMMARY = """
fragment WorkSummary on Work {
  id annictId title seasonName seasonYear media episodesCount watchersCount satisfactionRate viewerStatusState
  image { recommendedImageUrl }
}"""

    const val VIEWER = """
query Viewer { viewer { username name avatarUrl } }"""

    const val SEARCH_WORKS = """
query SearchWorks(${'$'}titles: [String!], ${'$'}first: Int!, ${'$'}after: String) {
  searchWorks(titles: ${'$'}titles, orderBy: { field: WATCHERS_COUNT, direction: DESC }, first: ${'$'}first, after: ${'$'}after) {
    nodes { ...WorkSummary }
    pageInfo { hasNextPage endCursor }
  }
}""" + WORK_SUMMARY

    const val SEASON_WORKS = """
query SeasonWorks(${'$'}seasons: [String!], ${'$'}first: Int!, ${'$'}after: String) {
  searchWorks(seasons: ${'$'}seasons, orderBy: { field: WATCHERS_COUNT, direction: DESC }, first: ${'$'}first, after: ${'$'}after) {
    nodes { ...WorkSummary }
    pageInfo { hasNextPage endCursor }
  }
}""" + WORK_SUMMARY

    const val WORK_DETAIL = """
query WorkDetail(${'$'}annictIds: [Int!]) {
  searchWorks(annictIds: ${'$'}annictIds, first: 1) {
    nodes {
      id annictId title titleKana titleRo malAnimeId seasonName seasonYear media episodesCount watchersCount reviewsCount
      satisfactionRate viewerStatusState noEpisodes officialSiteUrl wikipediaUrl twitterUsername
      image { recommendedImageUrl copyright }
      episodes(orderBy: { field: SORT_NUMBER, direction: ASC }, first: 300) {
        nodes { id annictId numberText title viewerDidTrack viewerRecordsCount }
      }
      casts(orderBy: { field: SORT_NUMBER, direction: ASC }, first: 50) { nodes { name character { name } } }
      staffs(orderBy: { field: SORT_NUMBER, direction: ASC }, first: 50) { nodes { name roleText } }
    }
  }
}"""

    const val LIBRARY = """
query Library(${'$'}states: [StatusState!], ${'$'}first: Int!, ${'$'}after: String) {
  viewer {
    libraryEntries(states: ${'$'}states, orderBy: { field: LAST_TRACKED_AT, direction: DESC }, first: ${'$'}first, after: ${'$'}after) {
      nodes {
        work { ...WorkSummary }
        nextEpisode { id annictId numberText title viewerDidTrack viewerRecordsCount }
      }
      pageInfo { hasNextPage endCursor }
    }
  }
}""" + WORK_SUMMARY

    const val UPDATE_STATUS = """
mutation UpdateStatus(${'$'}workId: ID!, ${'$'}state: StatusState!) {
  updateStatus(input: { workId: ${'$'}workId, state: ${'$'}state }) { work { id viewerStatusState } }
}"""

    const val CREATE_RECORD = """
mutation CreateRecord(${'$'}episodeId: ID!, ${'$'}ratingState: RatingState, ${'$'}comment: String) {
  createRecord(input: { episodeId: ${'$'}episodeId, ratingState: ${'$'}ratingState, comment: ${'$'}comment }) {
    record { id episode { id viewerDidTrack viewerRecordsCount } }
  }
}"""

    /** All documents, for the schema validation tool and tests. */
    val all: Map<String, String> = mapOf(
        "VIEWER" to VIEWER, "SEARCH_WORKS" to SEARCH_WORKS, "SEASON_WORKS" to SEASON_WORKS,
        "WORK_DETAIL" to WORK_DETAIL, "LIBRARY" to LIBRARY, "UPDATE_STATUS" to UPDATE_STATUS,
        "CREATE_RECORD" to CREATE_RECORD,
    )
}
