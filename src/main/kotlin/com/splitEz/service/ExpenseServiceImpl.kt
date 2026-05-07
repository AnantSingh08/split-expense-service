package com.splitEz.service

import com.splitEz.models.CreateExpenseRequest
import com.splitEz.models.CreatedExpense
import com.splitEz.models.DataIntegrityException
import com.splitEz.models.ExpenseSplit
import com.splitEz.models.SplitType
import com.splitEz.repository.ExpenseInsertRow
import com.splitEz.repository.ExpenseRepository
import com.splitEz.repository.GroupReadRepository
import com.splitEz.repository.SplitInsertRow
import java.math.BigDecimal
import java.util.UUID
import org.slf4j.LoggerFactory

class ExpenseServiceImpl(
    private val expenseRepository: ExpenseRepository,
    private val groupReadRepository: GroupReadRepository,
    private val userLookup: UserLookupPort,
) : ExpenseService {

    override suspend fun addExpenseFromRequest(
        requesterEmail: String,
        body: CreateExpenseRequest,
    ): CreatedExpense {
        val groupId =
            parseUuid(body.groupId) ?: throw IllegalArgumentException("invalid UUID for groupId")
        val splitType =
            try {
                SplitType.valueOf(body.splitType.trim().uppercase())
            } catch (_: IllegalArgumentException) {
                throw IllegalArgumentException("invalid splitType")
            }

        require(splitType == SplitType.EQUAL) { "only EQUAL splitType is supported" }
        require(body.amount > BigDecimal.ZERO) { "amount must be greater than zero" }

        if (!groupReadRepository.groupExists(groupId)) {
            throw IllegalArgumentException("group does not exist")
        }

        val requesterEmailNorm = requesterEmail.trim().lowercase()
        require(requesterEmailNorm.isNotEmpty()) { "requester email must not be blank" }
        val requesterOnGroup =
            groupReadRepository.memberEmailsPresentInGroup(groupId, setOf(requesterEmailNorm))
        if (!requesterOnGroup.contains(requesterEmailNorm)) {
            throw NotGroupMemberException()
        }

        val paidByEmailNorm = body.paidByEmail.trim().lowercase()
        require(paidByEmailNorm.isNotEmpty()) { "paidByEmail must not be blank" }
        val payerOnGroup =
            groupReadRepository.memberEmailsPresentInGroup(groupId, setOf(paidByEmailNorm))
        if (!payerOnGroup.contains(paidByEmailNorm)) {
            throw IllegalArgumentException("paidBy is not a member of this group")
        }

        val paidBy =
            userLookup.findUserIdByEmail(paidByEmailNorm)
                ?: throw IllegalArgumentException("unknown paidBy email: $paidByEmailNorm")

        val normalizedEmails =
            body.participants.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        require(normalizedEmails.isNotEmpty()) { "participants must not be empty" }
        require(normalizedEmails.distinct().size == normalizedEmails.size) { "participants must be unique" }

        val participants =
            normalizedEmails.map { email ->
                userLookup.findUserIdByEmail(email)
                    ?: throw IllegalArgumentException("unknown participant email: $email")
            }

        val emailSet = normalizedEmails.toSet()
        val presentEmails = groupReadRepository.memberEmailsPresentInGroup(groupId, emailSet)
        require(presentEmails == emailSet) { "every participant must be a group member (by email, ACTIVE or INVITED)" }

        val shareAmounts = EqualSplitCalculator.equalSharesHalfUp(body.amount, participants.size)
        if (paidByEmailNorm in emailSet) {
            log.warn(
                "paidByEmail is listed in participants: amount {} is split {} ways → {}. " +
                    "If the payer should not consume a share (e.g. xyz pays 1000 for you + one other only), " +
                    "omit paidByEmail from participants so the split is amount / (non-payers only).",
                body.amount,
                participants.size,
                shareAmounts,
            )
        }
        log.info(
            "addExpense split: paidBy={} paidByEmail={} participants={} shareAmounts={}",
            paidBy,
            paidByEmailNorm,
            normalizedEmails,
            shareAmounts,
        )

        val splits =
            participants.zip(shareAmounts).map { (userId, share) ->
                ExpenseSplit(userId = userId, amount = share)
            }

        val splitSum = splits.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.amount) }
        if (splitSum.compareTo(body.amount) != 0) {
            throw DataIntegrityException("split amounts must sum to total amount")
        }

        val expenseId =
            expenseRepository.insertExpenseWithSplits(
                expense =
                    ExpenseInsertRow(
                        groupId = groupId,
                        paidBy = paidBy,
                        amount = body.amount,
                        description = "",
                    ),
                splits = splits.map { SplitInsertRow(userId = it.userId, amount = it.amount) },
            )

        return CreatedExpense(
            expenseId = expenseId,
            groupId = groupId,
            paidBy = paidBy,
            amount = body.amount,
            splits = splits,
        )
    }

    private fun parseUuid(raw: String): UUID? = runCatching { UUID.fromString(raw.trim()) }.getOrNull()

    private companion object {
        private val log = LoggerFactory.getLogger(ExpenseServiceImpl::class.java)
    }
}
