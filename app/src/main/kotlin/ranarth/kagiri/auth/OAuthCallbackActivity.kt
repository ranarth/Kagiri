package ranarth.kagiri.auth

import android.app.Activity
import android.os.Bundle

/**
 * Placeholder callback receiver for separate `kagiri://` tracker OAuth redirect intents.
 * Full token exchange and UI handling are wired in later stages.
 */
class OAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Redirect URI available in intent?.data (kagiri://auth/<tracker>)
        finish()
    }
}
