package com.splitEz.db.tables

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.javatime.CurrentTimestampWithTimeZone
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object Groups : UUIDTable("groups") {
    val name = varchar("name", 255)
    val createdBy = uuid("created_by")
}

object GroupMembers : UUIDTable("group_members") {
    val groupId = reference("group_id", Groups, onDelete = ReferenceOption.CASCADE)
    val userId = uuid("user_id").nullable()
    val email = varchar("email", 320)
    val status = enumerationByName("status", 16, GroupMemberStatus::class)
}

object Expenses : UUIDTable("expenses") {
    val groupId = reference("group_id", Groups, onDelete = ReferenceOption.CASCADE)
    val paidBy = uuid("paid_by")
    val amount = decimal("amount", precision = 19, scale = 4)
    val description = text("description")
    val createdAt =
        timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)
}

object Splits : UUIDTable("splits") {
    val expenseId = reference("expense_id", Expenses, onDelete = ReferenceOption.CASCADE)
    val userId = uuid("user_id")
    val amount = decimal("amount", precision = 19, scale = 4)

    init {
        uniqueIndex("uq_splits_expense_id_user_id", expenseId, userId)
    }
}

object PersonalExpenses : UUIDTable("personal_expenses") {
    val userId = uuid("user_id")
    val amount = decimal("amount", precision = 19, scale = 4)
    val note = text("note")
    /** Calendar date of the expense (schema field: `date`). */
    val expenseDate = date("date")
}
