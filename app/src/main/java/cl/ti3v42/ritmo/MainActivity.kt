package cl.ti3v42.ritmo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import cl.ti3v42.ritmo.ui.LoginScreen
import cl.ti3v42.ritmo.ui.RitmoNav
import cl.ti3v42.ritmo.ui.RitmoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as RitmoApp
        setContent {
            RitmoTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var sessionUser by remember { mutableStateOf<String?>(null) }
                    val user = sessionUser
                    if (user == null) {
                        LoginScreen(auth = app.auth, onLoggedIn = { logged ->
                            app.game.setCurrentUser(logged)
                            sessionUser = logged
                        })
                    } else {
                        RitmoNav(app = app, username = user, onLogout = {
                            sessionUser = null
                        })
                    }
                }
            }
        }
    }
}
