package proov.domain.promise.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import proov.domain.group.service.GroupParticipation
import proov.domain.promise.dto.command.CreatePromiseCommand
import proov.domain.promise.dto.command.UpdatePromiseCommand
import proov.domain.promise.dto.response.PromiseSavedResponse
import proov.domain.promise.entity.Promise
import proov.domain.promise.repository.PromiseRepository
import proov.global.exception.CustomException
import proov.global.exception.ErrorCode
import java.time.Clock
import java.time.LocalDate

@Service
class PromiseService(
    private val promiseRepository: PromiseRepository,
    private val clock: Clock,
) {
    // 모임과 참여 행을 확인한 파사드 트랜잭션에 참여해 공약을 저장한다.
    @Transactional
    fun create(
        command: CreatePromiseCommand,
        participation: GroupParticipation,
        today: LocalDate,
    ): PromiseSavedResponse {
        val promise = Promise.create(
            groupMemberId = participation.membership.id,
            title = command.title,
            weeklyTargetDays = command.weeklyTargetDays,
            dailyTargetCount = command.dailyTargetCount,
            startsOn = command.startsOn,
            endsOn = command.endsOn,
            today = today,
            verificationMethods = command.verificationMethods,
        )
        promiseRepository.save(promise)

        return PromiseSavedResponse.from(promise, participation.group)
    }

    @Transactional
    fun update(
        command: UpdatePromiseCommand,
        participation: GroupParticipation,
        today: LocalDate,
    ): PromiseSavedResponse {
        val promise = getForUpdate(command.promiseId)
        promise.revise(
            title = command.title,
            weeklyTargetDays = command.weeklyTargetDays,
            dailyTargetCount = command.dailyTargetCount,
            startsOn = command.startsOn,
            endsOn = command.endsOn,
            today = today,
            verificationMethods = command.verificationMethods,
        )

        return PromiseSavedResponse.from(promise, participation.group)
    }

    // 공약을 먼저 영속 상태로 읽지 않고 소유자만 확인해, 모임 다음 공약 순서로 잠글 모임 ID를 반환한다.
    fun getGroupIdForOwner(
        userId: String,
        promiseId: String,
    ): String {
        val ownership = promiseRepository.findOwnership(promiseId) ?: throw CustomException(ErrorCode.PROMISE_NOT_FOUND)

        // 다른 회원의 공약은 설정 변경이나 삭제 대상으로 사용할 수 없다.
        if (ownership.ownerId != userId) {
            throw CustomException(ErrorCode.FORBIDDEN)
        }

        return ownership.groupId
    }

    // 인증 등 공약 하위 데이터 조회 전에 같은 모임의 현재 참여자인지 확인한다.
    @Transactional(readOnly = true)
    fun validateReadablePromise(
        userId: String,
        promiseId: String,
    ) {
        // 일반 조회에는 행 잠금을 잡지 않는다. 없는 공약과 모임 외부 접근은 같은 오류로 응답한다.
        if (!promiseRepository.existsVisiblePromise(promiseId, userId)) {
            throw CustomException(ErrorCode.PROMISE_NOT_FOUND)
        }
    }

    // 모임 다음 참여 행을 확인한 뒤 공약 한 행을 잠근다. 동시 수정과 삭제는 같은 공약에서 순서를 기다린다.
    @Transactional
    fun delete(
        promiseId: String,
    ) {
        val promise = getForUpdate(promiseId)
        val deletedAt = clock.instant()
        val historyRetained = promise.shouldRetainVerificationHistory(deletedAt)

        // 잠금 대기 중 24시간 경계를 넘을 수 있어 잠금을 얻은 뒤의 시각으로 판단한다.
        if (!historyRetained) {
            promiseRepository.deleteVerificationHistory(promiseId, deletedAt)
        }

        // 삭제 시점의 보존 결정을 함께 저장한다. 이후 기록 조회가 현재 시각으로 재판정하지 않도록 한다.
        promiseRepository.deleteWithHistoryPolicy(promiseId, deletedAt, historyRetained)
    }

    private fun getForUpdate(
        promiseId: String,
    ): Promise {
        return promiseRepository.findForUpdate(promiseId) ?: throw CustomException(ErrorCode.PROMISE_NOT_FOUND)
    }
}
