package com.example.data.network

/** Public routes only: session, proximity and navigation state never enter shared links. */
object HavenPublicLinks {
  const val ORIGIN = "https://haven-1-l032.onrender.com"
  fun offer(slug: String): String = publicPath("offers", slug)
  fun profile(handle: String): String = publicPath("profiles", handle)

  private fun publicPath(collection: String, identifier: String): String {
    require(identifier.matches(Regex("[A-Za-z0-9_-]+"))) { "Invalid public identifier" }
    return "$ORIGIN/$collection/$identifier"
  }
}
