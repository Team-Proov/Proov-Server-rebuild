package proov.domain.promise.repository

import com.querydsl.jpa.impl.JPAQueryFactory
import proov.domain.cheer.entity.QCheer.Companion.cheer
import proov.domain.group.entity.QGroup.Companion.group
import proov.domain.group.entity.QGroupMember
import proov.domain.promise.entity.QPromise.Companion.promise
import proov.domain.user.entity.QUser.Companion.user
import proov.domain.verification.entity.QVerification.Companion.verification
import java.time.Instant

class PromiseRepositoryCustomImpl(
    private val queryFactory: JPAQueryFactory,
) : PromiseRepositoryCustom {
    // 모임과 참여를 먼저 잠글 수 있도록 엔티티 대신 소유 회원과 모임 ID만 읽는다.
    override fun findOwnership(
        promiseId: String,
    ): PromiseOwnership? {
        val membership = QGroupMember("ownerMembership")
        val result = queryFactory.select(membership.groupId, membership.userId)
            .from(promise)
            .join(membership).on(membership.id.eq(promise.groupMemberId))
            .where(promise.id.eq(promiseId))
            .fetchOne() ?: return null

        return PromiseOwnership.of(result.get(membership.groupId)!!, result.get(membership.userId)!!)
    }

    // 현재 모임 참여자인지만 확인한다. 인증 수 조회를 위해 공약 엔티티나 상세 지표를 불러오지 않는다.
    override fun existsVisiblePromise(
        promiseId: String,
        viewerId: String,
    ): Boolean {
        val ownerMembership = QGroupMember("ownerMembership")
        val viewerMembership = QGroupMember("viewerMembership")

        return queryFactory.select(promise.id)
            .from(promise)
            .join(ownerMembership).on(ownerMembership.id.eq(promise.groupMemberId))
            .join(group).on(group.id.eq(ownerMembership.groupId))
            .join(user).on(user.id.eq(ownerMembership.userId))
            .join(viewerMembership).on(viewerMembership.groupId.eq(group.id), viewerMembership.userId.eq(viewerId))
            .where(promise.id.eq(promiseId))
            .fetchFirst() != null
    }

    // 24시간 미만 삭제에만 인증과 응원을 숨긴다. 두 UPDATE는 파사드 트랜잭션에서 함께 커밋하거나 롤백한다.
    override fun deleteVerificationHistory(
        promiseId: String,
        deletedAt: Instant,
    ) {
        queryFactory.update(verification)
            .set(verification.deletedAt, deletedAt)
            .set(verification.updatedAt, deletedAt)
            .where(verification.promiseId.eq(promiseId), verification.deletedAt.isNull)
            .execute()

        queryFactory.update(cheer)
            .set(cheer.deletedAt, deletedAt)
            .set(cheer.updatedAt, deletedAt)
            .where(cheer.promiseId.eq(promiseId), cheer.deletedAt.isNull)
            .execute()
    }

    // 공약 잠금을 유지한 상태에서 삭제 시각과 기록 보존 결정을 저장한다. 다른 요청의 기존 버전 갱신도 막는다.
    override fun deleteWithHistoryPolicy(
        promiseId: String,
        deletedAt: Instant,
        historyRetained: Boolean,
    ) {
        val updatedCount = queryFactory.update(promise)
            .set(promise.deletedAt, deletedAt)
            .set(promise.updatedAt, deletedAt)
            .set(promise.verificationHistoryRetained, historyRetained)
            .set(promise.version, promise.version.add(1))
            .where(promise.id.eq(promiseId), promise.deletedAt.isNull)
            .execute()

        check(updatedCount == 1L) { "잠근 공약 한 건의 삭제 상태가 저장되어야 합니다." }
    }

}
