package com.devking.cricmvp.ui.common

import androidx.annotation.StringRes
import com.devking.cricmvp.R
import com.devking.cricmvp.domain.model.ShotZone

/** The name of a zone as a fielder would say it: "Cover", "Square leg". */
@StringRes
fun ShotZone.labelRes(): Int = when (this) {
    ShotZone.THIRD_MAN -> R.string.zone_third_man
    ShotZone.POINT -> R.string.zone_point
    ShotZone.COVER -> R.string.zone_cover
    ShotZone.MID_OFF -> R.string.zone_mid_off
    ShotZone.MID_ON -> R.string.zone_mid_on
    ShotZone.MID_WICKET -> R.string.zone_mid_wicket
    ShotZone.SQUARE_LEG -> R.string.zone_square_leg
    ShotZone.FINE_LEG -> R.string.zone_fine_leg
}
