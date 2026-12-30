package com.nangua.nmcake.feature.widget

import com.nangua.nmcake.model.widget.WidgetAppearanceVariant

/** Widget types that are currently exposed by Android and by the appearance settings pager. */
internal val ActiveWidgetAppearanceVariants = WidgetAppearanceVariant.entries
    .filterNot { it == WidgetAppearanceVariant.WEEK_SCHEDULE }
