package com.prasoon.ledgerly.domain.usecase

import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.InboxScanResult
import javax.inject.Inject

class ScanInboxUseCase @Inject constructor(
    private val captureRepository: CaptureRepository
) {
    operator fun invoke(daysBack: Int = 90): InboxScanResult {
        return captureRepository.scanInbox(daysBack)
    }
}