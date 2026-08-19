package com.ramazanflow.terminal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ramazanflow.feature.terminal.TerminalRoute
import com.ramazanflow.feature.terminal.TerminalViewModel

class MainActivity : ComponentActivity() {
    private val terminalViewModel: TerminalViewModel by viewModels {
        val container = (application as CoinPonziApp).container
        TerminalViewModel.Factory(container.marketRepository, container.preferences)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TerminalRoute(terminalViewModel) }
    }

    override fun onStart() {
        super.onStart()
        terminalViewModel.start()
    }

    override fun onStop() {
        terminalViewModel.stop()
        super.onStop()
    }
}
