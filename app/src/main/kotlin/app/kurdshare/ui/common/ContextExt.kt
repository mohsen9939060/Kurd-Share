package app.kurdshare.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** Finds the hosting Activity from any (possibly wrapped) Context. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
