package app.campusdesk

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.campusdesk.data.Repository
import app.campusdesk.data.SessionStore
import app.campusdesk.ui.CampusDeskApp
import app.campusdesk.ui.theme.CampusDeskTheme

class CampusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}

object AppGraph {
    lateinit var session: SessionStore
        private set
    lateinit var repo: Repository
        private set

    fun init(app: Application) {
        session = SessionStore(app)
        repo = Repository(session)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CampusDeskTheme {
                CampusDeskApp()
            }
        }
    }
}
