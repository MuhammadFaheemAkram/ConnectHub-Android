package co.bitfuse.connecthub.core.push

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** The device's locale as the server accepts it: language and region only. */
class LocaleTagTest {
    @Test
    fun `regional preferences are dropped (the server refuses -u- extensions)`() {
        val locale = Locale.forLanguageTag("en-US-u-fw-mon-mu-celsius")
        assertEquals("en-US-u-fw-mon-mu-celsius", locale.toLanguageTag()) // what was sent before
        assertEquals("en-US", localeTag(locale))
    }

    @Test
    fun `language and region`() {
        assertEquals("ur-PK", localeTag(Locale.forLanguageTag("ur-PK")))
    }

    @Test
    fun `language only`() {
        assertEquals("en", localeTag(Locale.forLanguageTag("en")))
    }
}
