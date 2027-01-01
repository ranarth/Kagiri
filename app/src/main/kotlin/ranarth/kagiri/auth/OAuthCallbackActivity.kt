package ranarth.kagiri.auth

import android.app.Activity
import android.os.Bundle

class OAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
