package ru.otklik.client

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

enum class TopLevelDestination(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    MAIL(R.string.tab_mail, R.drawable.ic_mail),
    SURVEYS(R.string.tab_surveys, R.drawable.ic_poll),
    TICKETS(R.string.tab_tickets, R.drawable.ic_feedback),
}

@Composable
fun OtklikApp() {
    var current by rememberSaveable { mutableStateOf(TopLevelDestination.MAIL) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                TopLevelDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination == current,
                        onClick = { current = destination },
                        icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                        label = { Text(stringResource(destination.label)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (current) {
            TopLevelDestination.MAIL -> MailScreen(modifier)
            TopLevelDestination.SURVEYS -> SurveysScreen(modifier)
            TopLevelDestination.TICKETS -> TicketsScreen(modifier)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OtklikAppPreview() {
    OtklikTheme(dynamicColor = false) {
        OtklikApp()
    }
}
