package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.network.DohProvider
import ranarth.kagiri.network.DohValidationResult
import ranarth.kagiri.network.DohValidator

class DohProviderTest {
    @Test
    fun providersFollowYomikaOrderAndLabels() {
        assertEquals(
            listOf(
                "CleanBrowsing (Family Friendly)",
                "OpenDNS",
                "NextDNS",
                "Cloudflare (1.1.1.1)",
                "Google (Public DNS)",
                "AdGuard",
                "Off",
                "Custom",
            ),
            DohProvider.entries.map { it.displayName },
        )
    }

    @Test
    fun builtInProvidersHaveHttpsEndpointsAndBootstrapHosts() {
        DohProvider.entries
            .filter { it != DohProvider.SYSTEM && it != DohProvider.CUSTOM }
            .forEach { provider ->
                assertTrue(provider.displayName, provider.url?.startsWith("https://") == true)
                assertTrue(provider.displayName, provider.bootstrapHosts.isNotEmpty())
            }
    }

    @Test
    fun customUrlValidationKeepsYomikaMessages() {
        assertEquals(
            DohValidationResult.Invalid("Input your Valid DNS Url first"),
            DohValidator.validateCustomUrl(""),
        )
        assertEquals(
            DohValidationResult.Invalid("Input your Valid DNS Url first"),
            DohValidator.validateCustomUrl("http://dns.example.com/dns-query"),
        )
        assertTrue(
            DohValidator.validateCustomUrl("https://dns.example.com/dns-query")
                is DohValidationResult.Valid,
        )
        assertEquals("Applied", DohValidator.MESSAGE_APPLIED)
    }
}
