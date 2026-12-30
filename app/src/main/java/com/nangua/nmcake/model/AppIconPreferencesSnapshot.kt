package com.nangua.nmcake.model

import com.nangua.nmcake.*
import kotlinx.serialization.Serializable

@Serializable
data class AppIconPreferencesSnapshot(
    val mode: String,
    val style: String = "KANBAN",
    val followsSystemDarkMode: Boolean,
    val darkTheme: Boolean
)
