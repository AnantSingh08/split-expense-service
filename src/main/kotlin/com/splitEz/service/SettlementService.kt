package com.splitEz.service

import com.splitEz.models.SmartSettleRequest
import com.splitEz.models.SmartSettlementResult
import java.util.UUID

/** Smart settlement from pre-computed signed net balances (no ledger reads here). */
interface SettlementService {
    suspend fun smartSettle(
        requesterId: UUID,
        groupId: UUID,
    ): SmartSettlementResult

    /** Parses [body.groupId] then delegates to [smartSettle]. */
    suspend fun smartSettleFromRequest(requesterId: UUID, body: SmartSettleRequest): SmartSettlementResult
}
