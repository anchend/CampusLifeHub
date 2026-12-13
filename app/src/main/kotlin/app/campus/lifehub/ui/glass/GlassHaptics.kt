package app.campus.lifehub.ui.glass

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

enum class GlassHapticType {
  NONE,
  TICK,
  TAP,
  CONFIRM,
  REJECT
}

@Immutable
class GlassHaptics(private val view: View) {

  fun tick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      HapticFeedbackConstants.TEXT_HANDLE_MOVE
    } else {
      HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(constant)
  }

  fun tap() {
    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
  }

  fun confirm() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      HapticFeedbackConstants.CONFIRM
    } else {
      HapticFeedbackConstants.VIRTUAL_KEY
    }
    view.performHapticFeedback(constant)
  }

  fun reject() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      HapticFeedbackConstants.REJECT
    } else {
      HapticFeedbackConstants.LONG_PRESS
    }
    view.performHapticFeedback(constant)
  }

  fun perform(type: GlassHapticType) {
    when (type) {
      GlassHapticType.NONE -> Unit
      GlassHapticType.TICK -> tick()
      GlassHapticType.TAP -> tap()
      GlassHapticType.CONFIRM -> confirm()
      GlassHapticType.REJECT -> reject()
    }
  }
}

@Composable
fun rememberGlassHaptics(): GlassHaptics {
  val view = LocalView.current
  return remember(view) { GlassHaptics(view) }
}
