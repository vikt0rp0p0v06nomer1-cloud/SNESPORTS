package com.rocknrollracing.mobile

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * Transparent gameplay overlay. Attach above the emulator surface and forward
 * emitted Libretro joypad IDs to the core's input callback.
 *
 * SNES/libretro joypad IDs: B=0, Y=1, Select=2, Start=3,
 * Up/Down/Left/Right=4..7, A=8, X=9, L=10, R=11.
 */
class TouchControlsView(
    context: Context,
    private val onButton: (port: Int, libretroId: Int, pressed: Boolean) -> Unit
) : View(context) {
    private val controls = ControlsEditorActivity.loadItems(context)
    private val active = mutableMapOf<Int, Pair<String, Int>>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val ids = mapOf(
        "B" to 0, "A" to 8, "X" to 9, "START" to 3,
        "up" to 4, "down" to 5, "left" to 6, "right" to 7,
        "L" to 10, "R" to 11
    )

    init { isClickable = true }

    private fun radius(item: ControlItem) =
        (if (item.id in listOf("up","down","left","right")) 31f else if (item.id in listOf("L","R","START")) 25f else 29f) * density * item.scale

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        controls.forEach { item ->
            val x = item.x * width
            val y = item.y * height
            val r = radius(item)
            val pressed = active.values.any { it.first == item.id }
            val alpha = (item.alpha * 255).toInt().coerceIn(0,255)
            paint.alpha = alpha
            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(
                x-r*.28f, y-r*.32f, r*1.55f,
                intArrayOf(
                    if (pressed) Color.rgb(180,255,112) else Color.rgb(105,130,119),
                    if (pressed) Color.rgb(75,155,52) else Color.rgb(37,53,49),
                    Color.rgb(5,9,12)
                ), null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x,y,r,paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f*density
            paint.color = if(pressed) Color.rgb(190,255,120) else Color.rgb(166,184,171)
            canvas.drawCircle(x,y,r*.94f,paint)
            paint.strokeWidth = 1.2f*density
            paint.color = Color.rgb(8,15,14)
            canvas.drawCircle(x,y,r*.77f,paint)
            paint.style = Paint.Style.FILL
            paint.color = if(pressed) Color.WHITE else Color.rgb(130,235,91)
            paint.typeface = Typeface.create("sans-serif-condensed",Typeface.BOLD)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = (if(item.id=="START") 11f else 22f)*density
            val glyph = when(item.id) {
                "up"->"▲"; "down"->"▼"; "left"->"◀"; "right"->"▶"
                else->item.id
            }
            canvas.drawText(glyph,x,y+paint.textSize*.34f,paint)
            paint.alpha = 255
        }
    }

    private fun hit(x: Float, y: Float): ControlItem? =
        controls.asSequence().map { item ->
            val cx=item.x*width; val cy=item.y*height
            Triple(item,hypot((x-cx).toDouble(),(y-cy).toDouble()),radius(item))
        }.filter { it.second <= it.third*1.45f }.minByOrNull { it.second }?.first

    private fun press(pointerId: Int, x: Float, y: Float) {
        val item=hit(x,y) ?: return
        val button=ids[item.id] ?: return
        active[pointerId]=item.id to button
        onButton(0,button,true)
    }

    private fun release(pointerId: Int) {
        val pressed=active.remove(pointerId) ?: return
        // Keep a button held while another finger still owns the same control.
        if(active.values.none { it.second == pressed.second }) onButton(0,pressed.second,false)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> press(event.getPointerId(0),event.x,event.y)
            MotionEvent.ACTION_POINTER_DOWN -> {
                val i=event.actionIndex
                press(event.getPointerId(i),event.getX(i),event.getY(i))
            }
            MotionEvent.ACTION_POINTER_UP -> release(event.getPointerId(event.actionIndex))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                active.keys.toList().forEach(::release)
            }
        }
        invalidate()
        return true
    }

    fun releaseAll() {
        active.keys.toList().forEach(::release)
        invalidate()
    }
}
