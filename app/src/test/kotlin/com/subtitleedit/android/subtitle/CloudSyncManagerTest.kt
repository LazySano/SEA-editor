package com.subtitleedit.android.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncManagerTest {
  @Test
  fun pkceVerifierAndChallenge_areUrlSafeWithoutPadding() {
    val v1 = CloudSyncManager.generateCodeVerifier()
    val v2 = CloudSyncManager.generateCodeVerifier()
    assertNotEquals(v1, v2)
    assertTrue(v1.length >= 43)
    assertFalse(v1.contains("="))
    assertFalse(v1.contains("+"))
    assertFalse(v1.contains("/"))

    val c1 = CloudSyncManager.generateCodeChallenge(v1)
    assertEquals(43, c1.length)
    assertFalse(c1.contains("="))
  }

  @Test
  fun normalizeWebDavBaseUrl_trimsWhitespaceAndTrailingSlash() {
    assertEquals(
      "https://cloud.example.com/remote.php/dav/files/user",
      CloudSyncManager.normalizeWebDavBaseUrl("  https://cloud.example.com/remote.php/dav/files/user///  "),
    )
  }
}
