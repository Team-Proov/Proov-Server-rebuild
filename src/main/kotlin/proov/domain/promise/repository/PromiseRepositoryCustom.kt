package proov.domain.promise.repository

import java.time.Instant

interface PromiseRepositoryCustom {
    fun findOwnership(
        promiseId: String,
    ): PromiseOwnership?

    fun existsVisiblePromise(
        promiseId: String,
        viewerId: String,
    ): Boolean

    fun deleteVerificationHistory(
        promiseId: String,
        deletedAt: Instant,
    )

    fun deleteWithHistoryPolicy(
        promiseId: String,
        deletedAt: Instant,
        historyRetained: Boolean,
    )
}

class PromiseOwnership private constructor(
    val groupId: String,
    val ownerId: String,
) {
    companion object {
        fun of(
            groupId: String,
            ownerId: String,
        ): PromiseOwnership {
            return PromiseOwnership(groupId, ownerId)
        }
    }
}
