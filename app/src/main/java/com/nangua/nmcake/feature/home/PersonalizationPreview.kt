package com.nangua.nmcake.feature.home

import com.nangua.nmcake.model.AppState
import com.nangua.nmcake.model.ScheduleConfigEntity

/** Explicit appearance edits may refresh a frozen scene without replacing its course inputs. */
internal fun AppState.withPersonalizationConfig(candidate: ScheduleConfigEntity?): AppState =
    if (candidate != null && candidate.id == config.id && candidate != config) {
        copy(config = candidate)
    } else {
        this
    }
