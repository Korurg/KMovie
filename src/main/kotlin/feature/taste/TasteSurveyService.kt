package com.github.korurg.feature.taste

import com.github.korurg.database.TasteRepository
import com.github.korurg.database.domain.application.TasteReviewRecord
import com.github.korurg.feature.taste.domain.TastePreferenceSnapshot
import com.github.korurg.feature.taste.domain.TasteRotationRules
import com.github.korurg.feature.taste.domain.TasteStatementPicker
import com.github.korurg.feature.taste.domain.TasteSurveyCard
import com.github.korurg.feature.taste.domain.TasteWindow
import com.github.korurg.feature.taste.mapper.buildSurveyCard
import com.github.korurg.feature.taste.mapper.toDomainCandidate
import com.github.korurg.feature.taste.mapper.toOption
import com.github.korurg.feature.taste.mapper.toSnapshot
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

private val logger = KotlinLogging.logger {}

/**
 * Loads the current taste survey card, creates or re-shows it by the rotation rules,
 * and saves statement toggles and ratings.
 *
 * Card operations are serialized by one mutex so concurrent loads create at most one
 * card; blocking database work runs on [ioDispatcher]. Failures are logged on this
 * boundary and turned into `null`/empty results instead of crashing the caller.
 */
class TasteSurveyService(
    private val repository: TasteRepository,
    private val language: () -> Language,
    private val now: () -> Long = System::currentTimeMillis,
    private val random: Random = Random.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val picker = TasteStatementPicker(random)

    /** Current card, creating the next one when none is active; `null` hides the card. */
    suspend fun loadCard(): TasteSurveyCard? = withContext(ioDispatcher) {
        runCatchingCancellable { mutex.withLock { loadCardLocked() } }
            .onFailure { logger.error(it) { "taste: cannot load survey card" } }
            .getOrNull()
    }

    /** Toggles a statement on the active card and returns the updated card. */
    suspend fun toggleStatement(statementId: Long): TasteSurveyCard? = withContext(ioDispatcher) {
        runCatchingCancellable {
            mutex.withLock {
                val currentTime = now()
                val review = repository.currentReview(currentTime) ?: return@withLock null
                repository.toggleStatement(review.id, statementId, language(), currentTime)
                cardFor(review)
            }
        }.onFailure { logger.error(it) { "taste: cannot toggle statement $statementId" } }
            .getOrNull()
    }

    /** Saves the 0–10 rating of the active card and returns the updated card. */
    suspend fun saveRating(rating: Int): TasteSurveyCard? = withContext(ioDispatcher) {
        runCatchingCancellable {
            mutex.withLock {
                val currentTime = now()
                val review = repository.currentReview(currentTime) ?: return@withLock null
                val updated = repository.saveRating(
                    reviewId = review.id,
                    rating = rating,
                    now = currentTime,
                    firstRatingExpiresAt = TasteWindow.expiresAt(currentTime),
                )
                cardFor(updated)
            }
        }.onFailure { logger.error(it) { "taste: cannot save survey rating $rating" } }
            .getOrNull()
    }

    /** Raw preferences normalized to `[-1; 1]` for future recommendations. */
    suspend fun preferences(): List<TastePreferenceSnapshot> = withContext(ioDispatcher) {
        runCatchingCancellable { mutex.withLock { repository.preferences().map { it.toSnapshot() } } }
            .onFailure { logger.error(it) { "taste: cannot load preferences" } }
            .getOrDefault(emptyList())
    }

    private fun loadCardLocked(): TasteSurveyCard? {
        val currentTime = now()
        val active = repository.currentReview(currentTime)
        if (active != null) return cardFor(active)
        val currentLanguage = language()
        val candidates = repository.candidates(currentLanguage)
        if (candidates.isEmpty()) return null
        val picked = TasteRotationRules.nextCandidate(
            candidates = candidates.map { it.toDomainCandidate() },
            justShownTitleId = candidates.mapNotNull { repository.reviewByTitle(it.titleId) }
                .maxByOrNull { it.shownAt }
                ?.titleId,
            random = random,
        ) ?: return null
        val existing = repository.reviewByTitle(picked.titleId)
        val review = if (existing != null) {
            repository.reshowReview(existing.id, currentTime, TasteWindow.expiresAt(currentTime))
        } else {
            val offered = picker.pick(
                statements = repository.statements(currentLanguage).map { it.toOption() },
                candidate = picked,
            )
            repository.startReview(
                titleId = picked.titleId,
                statementIds = offered.map { it.statementId },
                shownAt = currentTime,
                expiresAt = TasteWindow.expiresAt(currentTime),
            )
        }
        return cardFor(review)
    }

    private fun cardFor(review: TasteReviewRecord): TasteSurveyCard? {
        val currentLanguage = language()
        val candidate = repository.candidate(review.titleId, currentLanguage) ?: return null
        val statements = repository.reviewStatements(review.id, currentLanguage)
        return buildSurveyCard(review, candidate, statements)
    }
}
