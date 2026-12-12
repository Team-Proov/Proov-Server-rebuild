package proov.domain.promise.facade

import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import proov.domain.group.service.GroupParticipationService
import proov.domain.promise.dto.command.CreatePromiseCommand
import proov.domain.promise.dto.command.UpdatePromiseCommand
import proov.domain.promise.dto.response.PromiseSavedResponse
import proov.domain.promise.service.PromiseService
import proov.domain.user.service.UserService
import java.time.Clock
import java.time.LocalDate

// 회원 조회는 UserService, 모임 참여 확인은 GroupParticipationService, 공약 처리는 PromiseService에 맡긴다.
@Component
class PromiseFacade(
    private val userService: UserService,
    private val groupParticipationService: GroupParticipationService,
    private val promiseService: PromiseService,
    private val clock: Clock,
) {
    // 모임과 참여를 확인하고 공약을 저장한다. 하위 서비스는 REQUIRED 전파로 같은 트랜잭션에 참여한다.
    @Transactional
    fun createPromise(
        userId: String,
        command: CreatePromiseCommand,
    ): PromiseSavedResponse {
        val today = LocalDate.now(clock)
        userService.getById(userId)
        val participation = groupParticipationService.getOpenParticipation(userId, command.groupId)

        return promiseService.create(command, participation, today)
    }

    // 작성자와 모임 상태를 확인한 뒤 공약을 잠가 설정 변경과 수정 횟수를 함께 반영한다.
    @Transactional
    fun updatePromise(
        userId: String,
        command: UpdatePromiseCommand,
    ): PromiseSavedResponse {
        val today = LocalDate.now(clock)
        userService.getById(userId)
        val groupId = promiseService.getGroupIdForOwner(userId, command.promiseId)
        val participation = groupParticipationService.getOpenParticipation(userId, groupId)

        return promiseService.update(command, participation, today)
    }

    // 회원과 현재 모임 참여를 확인하고 삭제한다. 인증 기록 보존은 서비스 내부에서 처리한다.
    @Transactional
    fun deletePromise(
        userId: String,
        promiseId: String,
    ) {
        userService.getById(userId)
        val groupId = promiseService.getGroupIdForOwner(userId, promiseId)
        groupParticipationService.getParticipation(userId, groupId)

        // 모임이 종료되어도 작성자는 공약을 삭제할 수 있다. 인증 기록 보존 여부만 생성 시각으로 구분한다.
        promiseService.delete(promiseId)
    }
}
