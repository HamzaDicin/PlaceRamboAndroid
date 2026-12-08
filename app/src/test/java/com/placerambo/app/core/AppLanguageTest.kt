package com.placerambo.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {
    @Test fun matchesLanguageTags() {
        assertEquals(AppLanguage.FR, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.FR, AppLanguage.fromTag("fr-DJ"))
        assertEquals(AppLanguage.AR, AppLanguage.fromTag("ar"))
        assertEquals(AppLanguage.SO, AppLanguage.fromTag("so"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en-GB"))
        assertNull(AppLanguage.fromTag("de"))
        assertNull(AppLanguage.fromTag(null))
    }

    @Test fun shareLinkMatchesWebsite() {
        assertEquals("https://placerambo.vercel.app/#listing-abc", AppConfig.listingShareUrl("abc"))
    }
}
