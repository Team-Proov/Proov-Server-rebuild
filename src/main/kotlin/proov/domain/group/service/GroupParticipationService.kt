package proov.domain.group.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import proov.domain.group.entity.Group
import proov.domain.group.entity.GroupMember
import proov.domain.group.repository.GroupMemberRepository
import proov.domain.group.repository.GroupRepository
import proov.global.exception.CustomException
import proov.global.exception.ErrorCode

// 공약 저장 전에 모임 상태와 참여 권한을 확인한다. 회원 저장소나 공약 저장소에는 의존하지 않는다.
@Service
class GroupParticipationService(
    private val groupRepository: GroupRepository,
    private val groupMemberRepository: GroupMemberRepository,
) {
    // 생성과 설정 변경에 필요한 진행 중 모임의 참여를 확인한다. 삭제는 종료된 모임에서도 허용하므로 이 검사를 사용하지 않는다.
    @Transactional
    fun getOpenParticipation(
        userId: String,
        groupId: String,
    ): GroupParticipation {
        val participation = getParticipation(userId, groupId)

        // 종료된 모임에서는 새 공약을 만들거나 기존 설정을 바꾸지 않는다.
        if (participation.group.endedAt != null) {
            throw CustomException(ErrorCode.PROMISE_GROUP_ENDED)
        }

        return participation
    }

    // 파사드의 트랜잭션에 참여한다. 모임 다음 참여 행에 공유 잠금을 잡아 저장 중 종료나 탈퇴를 막는다.
    // 일반 조회와 달리 PESSIMISTIC_READ 조회만 행 잠금을 요청하며 커밋이나 롤백 때 해제된다.
    @Transactional
    fun getParticipation(
        userId: String,
        groupId: String,
    ): GroupParticipation {
        val group = groupRepository.findSharedById(groupId)
            ?: throw CustomException(ErrorCode.GROUP_NOT_FOUND)
        val membership = groupMemberRepository.findSharedByGroupIdAndUserId(groupId, userId)
            ?: throw CustomException(ErrorCode.FORBIDDEN)

        return GroupParticipation(group, membership)
    }
}

data class GroupParticipation(
    val group: Group,
    val membership: GroupMember,
)
