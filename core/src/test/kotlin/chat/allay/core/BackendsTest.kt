package chat.allay.core

import kotlin.test.Test
import kotlin.test.assertEquals
import chat.allay.core.backend.Backends

class BackendsTest {
  @Test fun `allay-chat and its subdomains count, a lookalike doesn't`() {
    assertEquals(true, Backends.isAllayChat("https://allay.chat"))
    assertEquals(true, Backends.isAllayChat("https://ALLAY.chat./"))
    assertEquals(true, Backends.isAllayChat("https://eu.allay.chat/api"))
    assertEquals(false, Backends.isAllayChat("https://allay.chat.example.com"))
    assertEquals(false, Backends.isAllayChat("not a url"))
  }

  @Test fun `the notice names who keeps the data`() {
    assertEquals("consent.hosted", Backends.consentKey("https://allay.chat", ""))
    assertEquals("consent.copy", Backends.consentKey("https://allay.example.com", ""))
    assertEquals("consent.self", Backends.consentKey("http://localhost:3000", "a-plugin-token-of-24-chars"))
    assertEquals("consent.self", Backends.consentKey("https://allay.chat", "a-plugin-token-of-24-chars"))
  }
}
