package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.InboxScanResult
import javax.inject.Inject

class ScanInboxUseCase @Inject constructor(
    private val captureRepository: CaptureRepository
) {
    suspend operator fun invoke(daysBack: Int = 90): InboxScanResult {
        return captureRepository.scanInbox(daysBack)
    }
}