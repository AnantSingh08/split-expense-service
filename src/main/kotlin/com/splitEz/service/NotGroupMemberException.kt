package com.splitEz.service

/** Caller is not allowed to access this group (e.g. not an ACTIVE member). Maps to HTTP 403. */
class NotGroupMemberException(
    message: String = "not a member of this group",
) : Exception(message)
