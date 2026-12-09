package dji.v5.ux.core.ui.component

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.AppCompatTextView
import dji.v5.ux.R

/**
 * 支持描边的TextView
 */
open class StrokeTextView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : AppCompatTextView(ContextThemeWrapper(context, R.style.Widget_StrokeTextView), attrs, defStyleAttr) {

    var strokeWidth: Float = 0F
    var strokeColor: Int = 0

    var onDrawingFlag = false

    init {
        val newContext = getContext()
        val ta = newContext.obtainStyledAttributes(attrs, R.styleable.StrokeTextView)
        strokeWidth = ta.getDimension(R.styleable.StrokeTextView_uxsdk_textStrokeWidth, 0F)
        strokeColor = ta.getColor(R.styleable.StrokeTextView_uxsdk_textStrokeColor, 0)
        ta.recycle()


        try {
            val field = TextView::class.java.getDeclaredField("mShadowRadius")
            field.isAccessible = true
            field.setFloat(this, strokeWidth)
            field.isAccessible = false
        } catch (exception: Exception) {
            // 如果上面的方法失败了，使用下面这个备用方式
            setShadowLayer(strokeWidth, 0F, 0F, Color.TRANSPARENT)
        }
    }

    override fun invalidate() {
        if (!onDrawingFlag) {
            super.invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        onDrawingFlag = true
        val lastColor = textColors
        setTextColor(strokeColor)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidth
        super.onDraw(canvas)

        setTextColor(lastColor)
        paint.style = Paint.Style.FILL
        super.onDraw(canvas)
        onDrawingFlag = false
    }

//    override fun setText(text: CharSequence?, type: BufferType?) {
//        //这里text会为null，导致SmartController遥控器必现出现空指针问题：（其他遥控器没有问题，猜测跟Android版本有关）
//        // Android NullPointerException at android.text.BoringLayout.isBoring，必须加上该过滤逻辑。
//        if (TextUtils.isEmpty(text)) {
//            super.setText("", type)
//            return
//        }
//        if (text != getText()) {
//            super.setText(text, type)
//            requestFocus()
//        }
//    }
}