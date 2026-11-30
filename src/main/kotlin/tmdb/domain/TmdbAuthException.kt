package com.github.korurg.tmdb.domain

/** TMDB answered 401: the key is missing, wrong or revoked. */
class TmdbAuthException : RuntimeException("TMDB rejected the API key")
