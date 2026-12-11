package com.rocknrollracing.mobile

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import android.widget.*
import android.graphics.drawable.GradientDrawable
import kotlin.math.min

data class ControlItem(val id: String, val label: String, var x: Float, var y: Float, var scale: Float = 1f, var alpha: Float = .82f)

class ControlsEditorActivity : Activity() {
    private lateinit var canvas: ControlsCanvas
    private lateinit var selectedLabel: TextView
    private val items by lazy { loadItems(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(10,13,17)) }
        selectedLabel = TextView(this).apply { text = "Перетащи кнопки пальцем • выбери кнопку для настройки"; setTextColor(Color.WHITE); textSize = 13f; gravity = android.view.Gravity.CENTER; setPadding(8,8,8,8) }
        canvas = ControlsCanvas(this, items) { item -> selectedLabel.text = "Выбрана: ${item.label}" }
        root.addView(canvas, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(selectedLabel)
        val bar = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER; setPadding(5,5,5,9) }
        fun tool(text: String, action: () -> Unit) {
            bar.addView(Button(this@ControlsEditorActivity).apply { this.text=text; isAllCaps=false; setOnClickListener { action() } },
                LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        tool("Размер") { adjust(true) }
        tool("Прозрачность") { adjust(false) }
        tool("Сброс") { reset() }
        tool("Готово") { save(); finish() }
        root.addView(bar)
        setContentView(root)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun selected() = canvas.selectedItem
    private fun adjust(size: Boolean) {
        val item = selected() ?: return
        val seek = SeekBar(this).apply {
            max = 100
            progress = if (size) ((item.scale - .55f) / 1.25f * 100).toInt().coerceIn(0,100) else (item.alpha*100).toInt()
        }
        AlertDialog.Builder(this).setTitle(if(size) "Размер: ${item.label}" else "Прозрачность: ${item.label}")
            .setView(seek).setPositiveButton("Применить") { _,_ ->
                if(size) item.scale = .55f + seek.progress / 100f * 1.25f else item.alpha = seek.progress / 100f
                canvas.invalidate(); save()
            }.setNegativeButton("Отмена", null).show()
    }
    private fun reset() { val defaults = defaultItems(); items.forEach { old -> defaults.firstOrNull{it.id==old.id}?.let { old.x=it.x;old.y=it.y;old.scale=1f;old.alpha=.82f } }; canvas.invalidate(); save() }
    private fun save() {
        val p=getSharedPreferences("rnr_controls", MODE_PRIVATE).edit()
        items.forEach { p.putFloat("${it.id}_x",it.x).putFloat("${it.id}_y",it.y).putFloat("${it.id}_s",it.scale).putFloat("${it.id}_a",it.alpha) }
        p.apply()
    }

    companion object {
        fun defaultItems() = mutableListOf(
            ControlItem("up","Вверх",.115f,.57f), ControlItem("down","Вниз",.115f,.84f),
            ControlItem("left","Влево",.065f,.705f), ControlItem("right","Вправо",.165f,.705f),
            ControlItem("L","Поворот влево",.08f,.13f), ControlItem("R","Поворот вправо",.92f,.13f),
            ControlItem("B","B • газ",.91f,.82f), ControlItem("A","A • огонь",.84f,.67f),
            ControlItem("X","X • нитро",.91f,.51f), ControlItem("START","START • пауза",.57f,.91f)
        )
        fun loadItems(c: Context): MutableList<ControlItem> {
            val p=c.getSharedPreferences("rnr_controls",Context.MODE_PRIVATE)
            return defaultItems().onEach { it.x=p.getFloat("${it.id}_x",it.x);it.y=p.getFloat("${it.id}_y",it.y);it.scale=p.getFloat("${it.id}_s",1f);it.alpha=p.getFloat("${it.id}_a",.82f) }
        }
    }
}

class ControlsCanvas(context: Context, private val controls: MutableList<ControlItem>, private val onSelect: (ControlItem)->Unit) : View(context) {
    var selectedItem: ControlItem? = null
        private set
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds=RectF()
    private var dragging: ControlItem?=null
    private var dx=0f; private var dy=0f
    private val density=resources.displayMetrics.density
    private fun radius(item: ControlItem)= if(item.id in listOf("up","down","left","right")) 31f*density*item.scale else if(item.id=="L"||item.id=="R"||item.id=="START") 25f*density*item.scale else 29f*density*item.scale

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        c.drawColor(Color.rgb(17,22,27))
        paint.color=Color.rgb(29,37,43); paint.style=Paint.Style.FILL
        c.drawRect(0f,0f,width.toFloat(),height.toFloat(),paint)
        paint.color=Color.rgb(50,62,66);paint.textSize=14f*density;paint.textAlign=Paint.Align.CENTER
        c.drawText("CONTROL EDITOR  •  DRAG TO MOVE  •  SELECT THEN ADJUST",width/2f,28f*density,paint)
        controls.forEach { item ->
            val x=item.x*width; val y=item.y*height; val r=radius(item)
            paint.alpha=(item.alpha*255).toInt().coerceIn(0,255)
            paint.shader=RadialGradient(x-r*.25f,y-r*.3f,r*1.45f,intArrayOf(Color.rgb(105,125,119),Color.rgb(35,47,45),Color.rgb(5,9,11)),null,Shader.TileMode.CLAMP)
            paint.style=Paint.Style.FILL
            c.drawCircle(x,y,r,paint); paint.shader=null
            paint.style=Paint.Style.STROKE;paint.strokeWidth=3.2f*density;paint.color=Color.rgb(154,170,157);c.drawCircle(x,y,r*.94f,paint)
            paint.strokeWidth=1.2f*density;paint.color=Color.rgb(13,20,18);c.drawCircle(x,y,r*.78f,paint)
            paint.style=Paint.Style.FILL;paint.color=Color.rgb(102,226,75)
            paint.textAlign=Paint.Align.CENTER;paint.typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD);paint.textSize=(if(item.id=="START") 11f else 22f)*density
            val text=when(item.id){"up"->"▲";"down"->"▼";"left"->"◀";"right"->"▶";else->item.id}
            c.drawText(text,x,y+paint.textSize*.34f,paint)
            if(item==selectedItem){paint.color=Color.YELLOW;paint.style=Paint.Style.STROKE;paint.strokeWidth=2f*density;c.drawCircle(x,y,r+5*density,paint)}
            paint.alpha=255;paint.style=Paint.Style.FILL
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN -> {
                val hit=controls.minByOrNull { item -> val x=item.x*width;val y=item.y*height; kotlin.math.hypot((e.x-x).toDouble(),(e.y-y).toDouble()) }
                    ?.takeIf { item -> kotlin.math.hypot((e.x-item.x*width).toDouble(),(e.y-item.y*height).toDouble()) <= radius(item)*1.5f }
                if(hit!=null){selectedItem=hit;dragging=hit;dx=e.x-hit.x*width;dy=e.y-hit.y*height;onSelect(hit);invalidate();return true}
            }
            MotionEvent.ACTION_MOVE -> dragging?.let { it.x=((e.x-dx)/width).coerceIn(.03f,.97f);it.y=((e.y-dy)/height).coerceIn(.08f,.94f);invalidate();return true }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> { dragging=null;return true }
        }
        return true
    }
}
