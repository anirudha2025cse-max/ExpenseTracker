package com.personal.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.expensetracker.ui.LedgerViewModel
import com.personal.expensetracker.ui.navigation.ExpenseNavigation
import com.personal.expensetracker.ui.theme.ExpenseTheme

class MainActivity : ComponentActivity() {
    private val ledgerViewModel: LedgerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by ledgerViewModel.state.collectAsStateWithLifecycle()
            SideEffect {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (state.dark) SystemBarStyle.dark(transparent)
                    else SystemBarStyle.light(transparent, 0x66000000)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ExpenseTheme(dark = state.dark) { ExpenseNavigation(state, ledgerViewModel) }
        }
    }
}
