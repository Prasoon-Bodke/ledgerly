package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.CaptureRepository
import javax.inject.Inject

/**
 * Deletes only transactions imported from SMS and clears the scan marker so
 * future SMS imports start from a clean state. Does not touch MANUAL, CSV,
 * NOTIFICATION, or EMAIL rows.
 */
class ResetSmsImportUseCase @Inject constructor(
    private val captureRepository: CaptureRepository
) {
    suspend operator fun invoke(): Int = captureRepository.resetSmsImport()
}
