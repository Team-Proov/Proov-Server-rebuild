package proov.domain.verification.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import proov.domain.verification.repository.VerificationRepository

@Service
class VerificationService(
    private val verificationRepository: VerificationRepository,
) {
    @Transactional(readOnly = true)
    fun countByPromiseId(
        promiseId: String,
    ): Long {
        return verificationRepository.countByPromiseId(promiseId)
    }
}
