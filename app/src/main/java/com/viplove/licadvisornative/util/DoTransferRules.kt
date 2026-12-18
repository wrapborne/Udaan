package com.viplove.licadvisornative.util

import java.util.Calendar
import java.util.TimeZone

/**
 * An agent who moved to a new DO keeps all their policies, but the new DO only sees the
 * policies that are his: ones he uploaded from a proposal file, or with DOC on or after the
 * date the agent was attached to him. Everything else (older DOC, or DOC not known yet)
 * belongs to the previous DO and is shown only to the agent.
 */
object DoTransferRules {

    const val CREATED_BY_GMAIL_IMPORT = "gmail_import"
    const val CREATED_BY_PROPOSAL_UPLOAD = "proposal_upload"

    /** Uploaded by a DO from a proposal file (older uploads have a proposal number and no createdBy). */
    fun isProposalUpload(createdBy: String?, proposalNumber: String?): Boolean = when (createdBy) {
        CREATED_BY_PROPOSAL_UPLOAD -> true
        null, "" -> !proposalNumber.isNullOrBlank()
        else -> false
    }

    /**
     * True when the policy belongs to the agent's previous DO. [attachedSince] is the date the
     * agent joined [currentAdminId]; null means the agent never moved, so nothing is hidden.
     */
    fun isPreviousDoPolicy(
        attachedSince: Long?,
        currentAdminId: String,
        policyAdminId: String,
        createdBy: String?,
        proposalNumber: String?,
        doc: Long?
    ): Boolean {
        if (attachedSince == null) return false
        if (isProposalUpload(createdBy, proposalNumber) && policyAdminId == currentAdminId) return false
        if (doc == null || doc <= 0L) return true
        return doc < startOfDay(attachedSince)
    }

    /**
     * A first-year instalment of a previous DO's policy that was paid after the agent joined
     * the new DO counts in the new DO's first year premium. First year = instalments due
     * within 12 months of the DOC.
     */
    fun countsForNewDoFirstYear(doc: Long?, dueDate: Long?, paidDate: Long?, attachedSince: Long?): Boolean {
        if (doc == null || dueDate == null || paidDate == null || attachedSince == null) return false
        if (paidDate < startOfDay(attachedSince)) return false
        return dueDate >= startOfDay(doc) && dueDate < addMonths(startOfDay(doc), 12)
    }

    private fun startOfDay(millis: Long): Long = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun addMonths(millis: Long, months: Int): Long = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        timeInMillis = millis
        add(Calendar.MONTH, months)
    }.timeInMillis
}
