package com.nibrascode.araba.data.repository

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Client-side guard against runaway AI usage (accidental repeated taps, loops).
 * Server-side protection comes from Firebase App Check and the project's AI Logic quotas.
 */
@Singleton
class AiRateLimiter internal constructor(
  private val perMinute: Int,
  private val perDay: Int,
  private val clock: () -> Long,
) {
  @Inject constructor() : this(DEFAULT_PER_MINUTE, DEFAULT_PER_DAY, System::currentTimeMillis)

  private val timestamps = ArrayDeque<Long>()

  /** Records a request and returns true if it is allowed. */
  @Synchronized
  fun tryAcquire(): Boolean {
    val now = clock()
    while (timestamps.isNotEmpty() && now - timestamps.first() >= DAY_MS) timestamps.removeFirst()
    val lastMinute = timestamps.count { now - it < MINUTE_MS }
    if (lastMinute >= perMinute || timestamps.size >= perDay) return false
    timestamps.addLast(now)
    return true
  }

  companion object {
    const val DEFAULT_PER_MINUTE = 12
    const val DEFAULT_PER_DAY = 300
    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24 * 60 * 60_000L
  }
}

/** Thrown when the AI feature is used while unavailable (not configured or rate limited). */
class AiUnavailableException(message: String) : IllegalStateException(message)
