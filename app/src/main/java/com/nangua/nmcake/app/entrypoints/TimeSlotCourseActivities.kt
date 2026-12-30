// Preserve the shipped component FQCNs while Activity assembly belongs to app/.
package com.nangua.nmcake.feature.settings

import com.nangua.nmcake.app.ui.SettingsDetailActivityHost

/** Opaque Activity hosts are application assembly; the feature owns the editor content. */
class SpecialCourseEditorActivity : SettingsDetailActivityHost()
class NativeSpecialCourseEditorActivity : SettingsDetailActivityHost()
