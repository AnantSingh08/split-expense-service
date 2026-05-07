package com.splitEz.service

import com.splitEz.models.CreatedGroup
import java.util.UUID

/** Creates and lists groups (members ACTIVE / INVITED). No expense or balance logic. */
interface GroupService {
    /**
     * @param creatorEmail Caller email (e.g. from `x-user-email`); stored on the creator’s group member row.
     */
    suspend fun createGroup(
        creatorId: UUID,
        creatorEmail: String,
        name: String,
        memberEmails: List<String>,
    ): CreatedGroup

    /** Groups where [userId] is an **ACTIVE** member, each with full member list. */
    suspend fun getGroupsForUser(userId: UUID): List<CreatedGroup>
}
