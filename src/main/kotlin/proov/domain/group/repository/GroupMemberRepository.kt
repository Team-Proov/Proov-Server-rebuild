package proov.domain.group.repository

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import proov.domain.group.entity.GroupMember

interface GroupMemberRepository : JpaRepository<GroupMember, String> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select m from GroupMember m where m.groupId = :groupId and m.userId = :userId")
    fun findSharedByGroupIdAndUserId(
        groupId: String,
        userId: String,
    ): GroupMember?

    fun existsByGroupIdAndUserId(
        groupId: String,
        userId: String,
    ): Boolean

    fun findByGroupIdAndUserId(
        groupId: String,
        userId: String,
    ): GroupMember?

    fun countByGroupId(
        groupId: String,
    ): Long
}
