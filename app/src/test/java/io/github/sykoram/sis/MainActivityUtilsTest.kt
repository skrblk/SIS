package io.github.sykoram.sis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityUtilsTest {
    @Test
    fun isUrlAllowedAcceptsSisAndAuthHosts() {
        assertTrue(isUrlAllowed("https", "is.cuni.cz", "/studium/index.php"))
        assertTrue(isUrlAllowed("https", "www.is.cuni.cz", "/studium/eng/index.php"))
        assertTrue(isUrlAllowed("https", "is.cuni.cz", "/studium"))
        assertTrue(isUrlAllowed("https", "cas.cuni.cz", "/cas/login"))
        assertTrue(isUrlAllowed("https", "idp.cuni.cz", "/idp/profile/SAML2/Redirect/SSO"))
        assertTrue(isUrlAllowed("https", "ldapuser.cuni.cz", "/"))
        assertTrue(isUrlAllowed("HTTPS", "IS.CUNI.CZ", "/studium/predmety/index.php"))
    }

    @Test
    fun isUrlAllowedRejectsOutOfScopeAndSpoofedUrls() {
        assertFalse(isUrlAllowed("https", "is.cuni.cz", "/studium/v4"))
        assertFalse(isUrlAllowed("https", "is.cuni.cz", "/studium/v4/index.php"))
        assertFalse(isUrlAllowed("https", "is.cuni.cz", "/studium2/index.php"))
        assertFalse(isUrlAllowed("https", "cas.cuni.cz.evil.example", "/cas/login"))
        assertFalse(isUrlAllowed("https", "is.cuni.cz.evil.example", "/studium/index.php"))
        assertFalse(isUrlAllowed("https", "cuni.cz", "/"))
        assertFalse(isUrlAllowed("javascript", "is.cuni.cz", "/studium/index.php"))
        assertFalse(isUrlAllowed("mailto", null, null))
        assertFalse(isUrlAllowed("file", "", "/etc/hosts"))
    }

    @Test
    fun isSisUrlExcludesAuthHostsAndV4() {
        assertTrue(isSisUrl("https://is.cuni.cz/studium/index.php?id=abc"))
        assertTrue(isSisUrl("https://www.is.cuni.cz/studium/predmety/index.php"))
        assertFalse(isSisUrl("https://cas.cuni.cz/cas/login"))
        assertFalse(isSisUrl("https://idp.cuni.cz/"))
        assertFalse(isSisUrl("https://is.cuni.cz/studium/v4/"))
        assertFalse(isSisUrl("not a uri"))
        assertFalse(isSisUrl(null))
    }

    @Test
    fun getPageIdentifiersExtractsPathAndQueryTokens() {
        assertEquals(
            listOf("index"),
            getPageIdentifiers("https://is.cuni.cz/studium/index.php?id=abc&tid="),
        )
        assertEquals(
            listOf("predm_st2"),
            getPageIdentifiers("https://is.cuni.cz/studium/predm_st2/index.php?id=abc&KEY=1"),
        )
        assertEquals(
            listOf("predmety", "prohl"),
            getPageIdentifiers("https://is.cuni.cz/studium/eng/predmety/index.php?id=abc&do=prohl"),
        )
        assertEquals(
            listOf("omne", "email", "email_detail"),
            getPageIdentifiers(
                "https://is.cuni.cz/studium/omne/index.php?id=abc&do=email&doe=email_detail&arch=0",
            ),
        )
        assertEquals(emptyList<String>(), getPageIdentifiers("https://cas.cuni.cz/cas/login"))
    }

    @Test
    fun getPageIdentifiersAndScriptBuilderRejectUnsafeTokens() {
        val ids = getPageIdentifiers("https://is.cuni.cz/studium/index.php?do=%27%3Balert(1)%3B%2F%2F&doe=ok_2")
        assertEquals(listOf("index", "ok_2"), ids)

        val script = buildAddClassesScript(listOf("index", "bad';alert(1)", "index", "ok_2"))
        assertEquals("if (document.body) { document.body.classList.add('index','ok_2'); }", script)
        assertNull(buildAddClassesScript(listOf("';alert(1)")))
    }
}
