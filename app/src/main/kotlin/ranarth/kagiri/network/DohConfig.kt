package ranarth.kagiri.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import ranarth.kagiri.core.KagiriSettingsStore
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit

enum class DohProvider(
    val displayName: String,
    val url: String? = null,
    val bootstrapHosts: List<String> = emptyList(),
) {
    SYSTEM(displayName = "Off (System DNS)"),
    CLOUDFLARE(
        displayName = "Cloudflare",
        url = "https://cloudflare-dns.com/dns-query",
        bootstrapHosts = listOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001"),
    ),
    GOOGLE(
        displayName = "Google",
        url = "https://dns.google/dns-query",
        bootstrapHosts = listOf("8.8.4.4", "8.8.8.8", "2001:4860:4860::8888", "2001:4860:4860::8844"),
    ),
    ADGUARD(
        displayName = "AdGuard",
        url = "https://dns.adguard-dns.com/dns-query",
        bootstrapHosts = listOf("94.140.14.14", "94.140.15.15"),
    ),
    QUAD9(
        displayName = "Quad9",
        url = "https://dns.quad9.net/dns-query",
        bootstrapHosts = listOf("9.9.9.9", "149.112.112.112"),
    ),
    CUSTOM(displayName = "Custom"),
}

sealed interface DohValidationResult {
    data class Valid(val normalizedUrl: String) : DohValidationResult
    data class Invalid(val message: String) : DohValidationResult
}

object DohValidator {
    const val MESSAGE_INVALID = "Input your Valid DNS Url first"
    const val MESSAGE_APPLIED = "Applied"

    fun validateCustomUrl(rawUrl: String): DohValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return DohValidationResult.Invalid(MESSAGE_INVALID)
        }
        val parsed = trimmed.toHttpUrlOrNull()
        if (parsed == null || parsed.scheme != "https" || parsed.host.isBlank()) {
            return DohValidationResult.Invalid(MESSAGE_INVALID)
        }
        return DohValidationResult.Valid(parsed.toString())
    }
}

object KagiriHttpClient {
    fun build(
        provider: DohProvider = DohProvider.SYSTEM,
        customDohUrl: String = "",
        baseClient: OkHttpClient = OkHttpClient(),
    ): OkHttpClient {
        val dohUrl: HttpUrl?
        val bootstrapAddresses: List<InetAddress>

        when (provider) {
            DohProvider.SYSTEM -> return baseClient
            DohProvider.CUSTOM -> {
                val validation = DohValidator.validateCustomUrl(customDohUrl)
                dohUrl = if (validation is DohValidationResult.Valid) {
                    validation.normalizedUrl.toHttpUrlOrNull()
                } else {
                    null
                }
                bootstrapAddresses = emptyList()
            }
            else -> {
                dohUrl = provider.url?.toHttpUrlOrNull()
                bootstrapAddresses = provider.bootstrapHosts.mapNotNull { host ->
                    runCatching { InetAddress.getByName(host) }.getOrNull()
                }
            }
        }

        if (dohUrl == null) return baseClient

        val dnsBuilder = DnsOverHttps.Builder()
            .client(baseClient)
            .url(dohUrl)

        if (bootstrapAddresses.isNotEmpty()) {
            dnsBuilder.bootstrapDnsHosts(bootstrapAddresses)
        }

        return baseClient.newBuilder()
            .dns(dnsBuilder.build())
            .build()
    }

    fun fromSettings(settingsStore: KagiriSettingsStore): OkHttpClient {
        val timeoutSeconds = settingsStore.requestTimeoutSeconds.coerceAtLeast(1).toLong()
        val builder = OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)

        val userAgent = settingsStore.scraperUserAgent.trim().ifBlank {
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        }
        if (userAgent.isNotEmpty()) {
            builder.addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", userAgent)
                        .build(),
                )
            }
        }
        if (settingsStore.autoRetry) {
            builder.addInterceptor(RetryInterceptor(maxRetries = 2))
        }
        return build(
            provider = settingsStore.dohProvider,
            customDohUrl = settingsStore.customDohUrl,
            baseClient = builder.build(),
        )
    }

    private class RetryInterceptor(private val maxRetries: Int) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
            var attempt = 0
            while (true) {
                try {
                    return chain.proceed(chain.request())
                } catch (e: IOException) {
                    if (attempt >= maxRetries) throw e
                    attempt++
                }
            }
        }
    }
}
