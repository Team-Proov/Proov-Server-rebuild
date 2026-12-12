package proov.domain.verification.facade

import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import proov.domain.promise.service.PromiseService
import proov.domain.user.service.UserService
import proov.domain.verification.dto.response.VerificationCountResponse
import proov.domain.verification.service.VerificationService

@Component
class VerificationFacade(
    private val userService: UserService,
    private val promiseService: PromiseService,
    private val verificationService: VerificationService,
) {
    // 회원과 공약 조회 권한을 확인하고 인증 수만 반환한다. 삭제 화면에 한정된 판단은 하지 않는다.
    @Transactional(readOnly = true)
    fun getVerificationCount(
        userId: String,
        promiseId: String,
    ): VerificationCountResponse {
        userService.getById(userId)
        promiseService.validateReadablePromise(userId, promiseId)

        return VerificationCountResponse.of(verificationService.countByPromiseId(promiseId))
    }
}
