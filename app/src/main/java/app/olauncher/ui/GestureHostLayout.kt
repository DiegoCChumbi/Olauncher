package app.olauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Wraps the horizontal ViewPager2 to detect vertical swipe-up (open app drawer)
 * and swipe-down (expand notification shade) across all pages without interfering
 * with horizontal paging or vertical scrolling inside child lists.
 */
class GestureHostLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    var onSwipeUp: (() -> Unit)? = null
    var onSwipeDown: (() -> Unit)? = null
    var onSwipeRight: (() -> Unit)? = null
    var canTriggerSwipeRight: () -> Boolean = { false }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val swipeThresholdPx = (72 * resources.displayMetrics.density)

    private var downX = 0f
    private var downY = 0f
    private var interceptingVertical = false
    private var interceptingHorizontalRight = false
    private var gestureHandled = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                interceptingVertical = false
                interceptingHorizontalRight = false
                gestureHandled = false
            }

            MotionEvent.ACTION_MOVE -> {
                if (interceptingVertical || interceptingHorizontalRight || ev.pointerCount > 1) {
                    return interceptingVertical || interceptingHorizontalRight
                }
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (abs(dy) > touchSlop && abs(dy) > abs(dx) * 1.25f) {
                    val isSwipingUp = dy < 0
                    val isBottomEdge = height > 0 && downY >= height * 0.85f
                    val canChildScroll = if (isSwipingUp) {
                        !isBottomEdge && canChildScrollVertically(this, downX, downY, 1)
                    } else {
                        canChildScrollVertically(this, downX, downY, -1)
                    }
                    if (!canChildScroll) {
                        interceptingVertical = true
                        return true
                    }
                } else if (dx > touchSlop && abs(dx) > abs(dy) * 1.25f && canTriggerSwipeRight()) {
                    interceptingHorizontalRight = true
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                interceptingVertical = false
                interceptingHorizontalRight = false
                gestureHandled = false
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (interceptingVertical && !gestureHandled) {
                    val dy = event.y - downY
                    if (dy < -swipeThresholdPx) {
                        gestureHandled = true
                        onSwipeUp?.invoke()
                        return true
                    } else if (dy > swipeThresholdPx) {
                        gestureHandled = true
                        onSwipeDown?.invoke()
                        return true
                    }
                } else if (interceptingHorizontalRight && !gestureHandled) {
                    val dx = event.x - downX
                    if (dx > swipeThresholdPx) {
                        gestureHandled = true
                        onSwipeRight?.invoke()
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                if (interceptingVertical && !gestureHandled) {
                    val dy = event.y - downY
                    if (dy < -swipeThresholdPx * 0.6f) {
                        onSwipeUp?.invoke()
                    } else if (dy > swipeThresholdPx * 0.6f) {
                        onSwipeDown?.invoke()
                    }
                } else if (interceptingHorizontalRight && !gestureHandled) {
                    val dx = event.x - downX
                    if (dx > swipeThresholdPx * 0.6f) {
                        onSwipeRight?.invoke()
                    }
                }
                interceptingVertical = false
                interceptingHorizontalRight = false
                gestureHandled = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                interceptingVertical = false
                interceptingHorizontalRight = false
                gestureHandled = false
            }
        }
        return super.onTouchEvent(event) || interceptingVertical || interceptingHorizontalRight
    }

    private fun canChildScrollVertically(view: View, x: Float, y: Float, direction: Int): Boolean {
        if (view is ViewGroup) {
            val scrolledX = x + view.scrollX
            val scrolledY = y + view.scrollY
            for (i in view.childCount - 1 downTo 0) {
                val child = view.getChildAt(i)
                if (child.visibility != View.VISIBLE) continue
                if (scrolledX >= child.left && scrolledX < child.right &&
                    scrolledY >= child.top && scrolledY < child.bottom
                ) {
                    val childX = scrolledX - child.left
                    val childY = scrolledY - child.top
                    if (canChildScrollVertically(child, childX, childY, direction)) {
                        return true
                    }
                }
            }
        }
        return view !== this && view.canScrollVertically(direction)
    }
}
