package com.example

import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.model.Workspace
import com.example.util.OvertimeTimeUtils
import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun resolveWebPortalUrl_migratesLegacyWebAppToVercel() {
    val legacyWorkspace = Workspace(
      id = "ws_1",
      name = "PT Test",
      joinCode = "LMB-PZS5LS",
      webPortalUrl = "https://gen-lang-client-0831362450.web.app/?code=LMB-PZS5LS"
    )
    assertEquals(
      "https://catatanlembur.vercel.app/?code=LMB-PZS5LS",
      OvertimeTimeUtils.resolveWebPortalUrl(legacyWorkspace)
    )

    val customVercelWorkspace = legacyWorkspace.copy(
      webPortalUrl = "https://catatanlembur.vercel.app/?code=LMB-PZS5LS&team=demo"
    )
    assertEquals(
      "https://catatanlembur.vercel.app/?code=LMB-PZS5LS&team=demo",
      OvertimeTimeUtils.resolveWebPortalUrl(customVercelWorkspace)
    )
  }

  @Test
  fun overtimeEntry_effectiveReviewer_prefersApprovedByFieldsAndFormatsTimestamp() {
    val ts = Timestamp(Date(1_795_900_000_000L))
    val entry = OvertimeEntry(
      id = "ot_1",
      status = OvertimeStatus.APPROVED.name,
      reviewedByName = "Fallback Admin",
      approvedByName = "Renfi Kurnia",
      approvedByEmail = "renfi@example.com",
      approvedAt = ts
    )
    assertEquals("Renfi Kurnia", entry.effectiveReviewerName())
    assertEquals(ts, entry.effectiveReviewedAt())
    assertTrue(OvertimeTimeUtils.formatTimestampIndonesian(ts).isNotBlank())
    assertTrue(OvertimeTimeUtils.formatTimestampShortIndonesian(ts).contains("/"))

    val legacyEntry = OvertimeEntry(
      id = "ot_2",
      status = OvertimeStatus.REJECTED.name,
      reviewedByName = "Budi Santoso",
      reviewedAt = ts
    )
    assertEquals("Budi Santoso", legacyEntry.effectiveReviewerName())
    assertEquals(ts, legacyEntry.effectiveReviewedAt())
  }
}
