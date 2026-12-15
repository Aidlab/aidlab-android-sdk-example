@file:Suppress("FunctionName")

package com.aidlab.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aidlab.sdk.Discovery
import java.util.Locale

@Composable
fun DeviceListItem(
    device: Discovery.AidlabResult,
    onDeviceClick: (Discovery.AidlabResult) -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onDeviceClick(device) }
                .padding(8.dp),
        backgroundColor = Color.White,
        elevation = 4.dp,
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(text = device.name ?: "Aidlab", style = MaterialTheme.typography.h6)
            Text(text = device.address.lowercase(Locale.ROOT), style = MaterialTheme.typography.body2)
        }
    }
}
