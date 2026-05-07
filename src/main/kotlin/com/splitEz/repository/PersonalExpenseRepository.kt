package com.splitEz.repository

import com.splitEz.db.dbSuspendTransaction
import com.splitEz.db.tables.PersonalExpenses
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class PersonalExpenseRecord(
    val id: UUID,
    val userId: UUID,
    val amount: BigDecimal,
    val note: String,
    val date: LocalDate,
)

data class PersonalExpenseInsert(
    val userId: UUID,
    val amount: BigDecimal,
    val note: String,
    val date: LocalDate,
)

data class PersonalExpenseUpdate(
    val amount: BigDecimal,
    val note: String,
    val date: LocalDate,
)

interface PersonalExpenseRepository {
    suspend fun insert(row: PersonalExpenseInsert): UUID

    suspend fun listByUser(userId: UUID): List<PersonalExpenseRecord>

    suspend fun findByIdAndUser(id: UUID, userId: UUID): PersonalExpenseRecord?

    suspend fun update(id: UUID, userId: UUID, update: PersonalExpenseUpdate): Boolean

    suspend fun delete(id: UUID, userId: UUID): Boolean
}

class PersonalExpenseRepositoryImpl : PersonalExpenseRepository {
    override suspend fun insert(row: PersonalExpenseInsert): UUID =
        dbSuspendTransaction {
            val id = UUID.randomUUID()
            PersonalExpenses.insert {
                it[PersonalExpenses.id] = EntityID(id, PersonalExpenses)
                it[PersonalExpenses.userId] = row.userId
                it[PersonalExpenses.amount] = row.amount
                it[PersonalExpenses.note] = row.note
                it[PersonalExpenses.expenseDate] = row.date
            }
            id
        }

    override suspend fun listByUser(userId: UUID): List<PersonalExpenseRecord> =
        dbSuspendTransaction {
            PersonalExpenses
                .selectAll()
                .where { PersonalExpenses.userId eq userId }
                .orderBy(PersonalExpenses.expenseDate to SortOrder.DESC)
                .map { it.toRecord() }
        }

    override suspend fun findByIdAndUser(id: UUID, userId: UUID): PersonalExpenseRecord? =
        dbSuspendTransaction {
            PersonalExpenses
                .selectAll()
                .where {
                    (PersonalExpenses.id eq EntityID(id, PersonalExpenses)) and
                        (PersonalExpenses.userId eq userId)
                }
                .singleOrNull()
                ?.toRecord()
        }

    override suspend fun update(
        id: UUID,
        userId: UUID,
        update: PersonalExpenseUpdate,
    ): Boolean =
        dbSuspendTransaction {
            PersonalExpenses.update(
                {
                    (PersonalExpenses.id eq EntityID(id, PersonalExpenses)) and
                        (PersonalExpenses.userId eq userId)
                },
            ) {
                it[PersonalExpenses.amount] = update.amount
                it[PersonalExpenses.note] = update.note
                it[PersonalExpenses.expenseDate] = update.date
            } > 0
        }

    override suspend fun delete(id: UUID, userId: UUID): Boolean =
        dbSuspendTransaction {
            PersonalExpenses.deleteWhere {
                (PersonalExpenses.id eq EntityID(id, PersonalExpenses)) and (PersonalExpenses.userId eq userId)
            } > 0
        }

    private fun ResultRow.toRecord(): PersonalExpenseRecord =
        PersonalExpenseRecord(
            id = this[PersonalExpenses.id].value,
            userId = this[PersonalExpenses.userId],
            amount = this[PersonalExpenses.amount],
            note = this[PersonalExpenses.note],
            date = this[PersonalExpenses.expenseDate],
        )
}
