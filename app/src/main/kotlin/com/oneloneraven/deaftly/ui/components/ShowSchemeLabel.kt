package com.oneloneraven.deaftly.ui.components

import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.ShowScheme

internal fun ShowScheme.labelRes(): Int =
    when (this) {
        ShowScheme.BlackOnWhite -> R.string.show_scheme_black_on_white
        ShowScheme.WhiteOnBlack -> R.string.show_scheme_white_on_black
        ShowScheme.YellowOnBlack -> R.string.show_scheme_yellow_on_black
    }
