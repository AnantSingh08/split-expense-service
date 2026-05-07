package com.splitEz.service

import com.splitEz.models.SmartSettleRequest
import com.splitEz.models.SmartSettlementResult
import com.splitEz.repository.GroupReadRepository
import java.util.UUID

class SettlementServiceImpl(
    private val balanceService: BalanceService,
    private val groupReadRepository: GroupReadRepository,
) : SettlementService {

    override suspend fun smartSettleFromRequest(
        requesterId: UUID,
        body: SmartSettleRequest,
    ): SmartSettlementResult {
        val groupId =
            runCatching { UUID.fromString(body.groupId.trim()) }.getOrNull()
                ?: throw IllegalArgumentException("invalid groupId")
        return smartSettle(requesterId, groupId)
    }

    override suspend fun smartSettle(
        requesterId: UUID,
        groupId: UUID,
    ): SmartSettlementResult {
        if (!groupReadRepository.groupExists(groupId)) {
            throw IllegalArgumentException("group does not exist")
        }
        if (!groupReadRepository.userIsActiveMemberOfGroup(groupId, requesterId)) {
            throw NotGroupMemberException()
        }

        val net = balanceService.computeNetBalancesForGroup(groupId)

        // Credits vs debits and post-settlement residuals are validated inside [GreedySettlementCalculator].
        val settlements = GreedySettlementCalculator.settle(net)
        return SmartSettlementResult(groupId = groupId, settlements = settlements)
    }
}
