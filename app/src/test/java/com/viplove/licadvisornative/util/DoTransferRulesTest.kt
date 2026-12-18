package com.viplove.licadvisornative.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class DoTransferRulesTest {
    private fun d(s: String) = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") }.parse(s)!!.time
    private val since = d("01-10-2026")

    @Test fun neverMovedHidesNothing() =
        assertFalse(DoTransferRules.isPreviousDoPolicy(null, "do2", "do2", "gmail_import", null, d("01-01-2020")))

    @Test fun olderDocIsPreviousDo() =
        assertTrue(DoTransferRules.isPreviousDoPolicy(since, "do2", "do2", "gmail_import", null, d("20-06-2026")))

    @Test fun docOnOrAfterDateIsCurrentDo() {
        assertFalse(DoTransferRules.isPreviousDoPolicy(since, "do2", "do2", "gmail_import", null, d("01-10-2026")))
        assertFalse(DoTransferRules.isPreviousDoPolicy(since, "do2", "do2", "gmail_import", null, d("15-11-2026")))
    }

    @Test fun unknownDocStaysWithAgent() =
        assertTrue(DoTransferRules.isPreviousDoPolicy(since, "do2", "do2", "gmail_import", null, null))

    @Test fun doUploadedProposalIsAlwaysHis() {
        assertFalse(DoTransferRules.isPreviousDoPolicy(since, "do2", "do2", "proposal_upload", "123456", d("01-09-2026")))
        // Older upload without createdBy but with a proposal number
        assertFalse(DoTransferRules.isPreviousDoPolicy(since, "do2", "do2", null, "123456", d("01-09-2026")))
        // Uploaded by another DO: not his
        assertTrue(DoTransferRules.isPreviousDoPolicy(since, "do2", "do1", "proposal_upload", "123456", d("01-09-2026")))
    }

    @Test fun firstYearInstalmentPaidAfterMoveCounts() {
        val doc = d("20-06-2026")
        assertTrue(DoTransferRules.countsForNewDoFirstYear(doc, d("20-12-2026"), d("22-12-2026"), since))
        // paid before the move
        assertFalse(DoTransferRules.countsForNewDoFirstYear(doc, d("20-09-2026"), d("20-09-2026"), since))
        // second-year (renewal) instalment
        assertFalse(DoTransferRules.countsForNewDoFirstYear(doc, d("20-06-2027"), d("21-06-2027"), since))
        // last first-year instalment
        assertTrue(DoTransferRules.countsForNewDoFirstYear(doc, d("20-05-2027"), d("25-05-2027"), since))
    }
}
