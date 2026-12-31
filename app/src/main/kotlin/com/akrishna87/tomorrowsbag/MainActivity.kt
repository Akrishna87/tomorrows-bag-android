package com.akrishna87.tomorrowsbag

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.akrishna87.tomorrowsbag.ui.TomorrowsBagViewModel
import com.akrishna87.tomorrowsbag.ui.TomorrowsBagViewModelFactory
import com.akrishna87.tomorrowsbag.ui.navigation.TomorrowsBagNavHost
import com.akrishna87.tomorrowsbag.ui.theme.TomorrowsBagTheme

class MainActivity : ComponentActivity() {
    // Scoped to the activity (not a per-screen composable) so switching between
    // the Kid and Parent tabs never loses the in-progress draft selection or
    // re-queries the database.
    private val viewModel: TomorrowsBagViewModel by viewModels {
        val app = application as TomorrowsBagApp
        TomorrowsBagViewModelFactory(app.repository, app.profilePrefs)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            TomorrowsBagTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    TomorrowsBagNavHost(viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The app is often left open overnight, so "tomorrow" may have moved on.
        viewModel.refreshDate()
    }
}
